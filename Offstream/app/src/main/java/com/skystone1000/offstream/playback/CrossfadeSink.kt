package com.skystone1000.offstream.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import com.skystone1000.offstream.media.entries
import com.skystone1000.offstream.media.replayGainDb
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Sits between the player and Android's sound output, and lets one song fade into the next. The player decodes a song
 * faster than it is heard, so this can hold the last seconds of one back until the start of the next has arrived.
 * When a fade begins it passes the new song's times on, and that is what moves the player to the next song.
 *
 * It also levels the volume, because during a fade each song needs its own. With both turned off, and for videos,
 * everything goes straight through.
 *
 * All calls come from the player's own thread, which also asks for [seconds] and [level].
 */
@OptIn(UnstableApi::class)
class CrossfadeSink(private val out: AudioSink, private val seconds: () -> Int, private val level: () -> Boolean) : ForwardingAudioSink(out) {
    private class Chunk(val data: ByteBuffer, val timeUs: Long)

    /** One song, from its first sound that isn't in [out] yet. */
    private inner class Song(val config: AudioSink.AudioSinkConfig, var offsetUs: Long, val item: FadeItem?) {
        val format: Format = config.format
        val isPcm = format.sampleMimeType == MimeTypes.AUDIO_RAW && (format.pcmEncoding == C.ENCODING_PCM_16BIT || format.pcmEncoding == C.ENCODING_PCM_FLOAT)
        val isFloat = format.pcmEncoding == C.ENCODING_PCM_FLOAT
        val frameBytes = if (isPcm) format.channelCount * (if (isFloat) Float.SIZE_BYTES else Short.SIZE_BYTES) else 1

        /** How much of it is held back, in seconds. 0 for what never fades. */
        val holds = if (isPcm && item?.isVideo == false) seconds() else 0

        /** [out] cuts off the silence that encoders add, but it can't do that for a song that is held back. */
        val outConfig: AudioSink.AudioSinkConfig = if (holds == 0) config else config.withFormat(format.buildUpon().setEncoderDelay(0).setEncoderPadding(0).build())
        val gainDb = if (item?.isVideo == false) replayGainDb(format.metadata.entries()) else null

        val chunks = ArrayDeque<Chunk>()
        var frames = 0L
        var hasSound = false

        /** Nothing more of it will come. */
        var isComplete = false

        /** The sound doesn't follow on what was before it. */
        var jumps = false

        /** How long the song before it fades into this one. */
        var fadeMs = 0L
        var gain = wantedGain()
        var converter: PcmConverter? = null
        var endUs = 0L

        fun wantedGain() = if (level() && isPcm) levelGain(gainDb) else 1f
        fun framesIn(ms: Long) = ms * format.sampleRate / 1_000
        fun framesAt(us: Long) = (us * format.sampleRate + 500_000) / 1_000_000 // To the nearest one, because times are rounded down.
        fun toUs(frames: Long) = if (isPcm) frames * 1_000_000 / format.sampleRate else 0

        fun add(chunk: Chunk) {
            chunks.addLast(chunk)
            frames += chunk.data.remaining() / frameBytes
            hasSound = true
        }

        /** The next piece, of no more than [most] frames. */
        fun take(most: Long = Long.MAX_VALUE): Chunk {
            val chunk = chunks.removeFirst()
            val size = chunk.data.remaining() / frameBytes
            if (size <= most) {
                frames -= size
                return chunk
            }
            val rest = chunk.data.duplicate().order(chunk.data.order()).apply { position(position() + most.toInt() * frameBytes) }
            chunks.addFirst(Chunk(rest, chunk.timeUs + toUs(most)))
            chunk.data.limit(rest.position())
            frames -= most
            return chunk
        }

        fun complete() {
            if (isComplete) return
            isComplete = true
            var cut = if (holds > 0) minOf(format.encoderPadding.toLong(), frames) else 0
            while (cut > 0) {
                val last = chunks.removeLast()
                val size = last.data.remaining() / frameBytes
                val n = minOf(size.toLong(), cut).toInt()
                last.data.limit(last.data.limit() - n * frameBytes)
                if (n < size) chunks.addLast(last)
                frames -= n
                cut -= n
            }
        }
    }

    /** The end of a song that is fading out. It is brought into the output's format piece by piece, because all at once takes too long. */
    private inner class Tail(private val song: Song, output: Format) {
        val channels = output.channelCount
        private val frames = (song.frames * output.sampleRate / song.format.sampleRate).coerceAtLeast(1)
        private var done = 0L
        private var piece = FloatArray(0)
        private var at = 0

        /** False at its end. */
        fun hasMore(): Boolean {
            while (at >= piece.size) {
                piece = when {
                    song.chunks.isNotEmpty() -> song.render(song.take(PIECE_FRAMES))
                    else -> song.converter?.finish()?.also { song.converter = null } ?: return false
                }
                at = 0
            }
            return true
        }

        fun nextSample() = piece[at++]
        fun nextProgress() = done++.toFloat() / frames
    }

    /** The song that is heard first, then those that were decoded after it. */
    private val songs = ArrayDeque<Song>()
    private var tail: Tail? = null

    /** What [out] was given but hasn't taken yet. It has to get the same buffer again. */
    private var feeding: Chunk? = null
    private var direct: ByteBuffer? = null

    /** The song whose format [out] is open for. Others are converted to it while nothing is reopened. */
    private var opened: Song? = null
    private var lastConfig: AudioSink.AudioSinkConfig? = null
    private var offsetUs = 0L
    private var jumped = false
    private var problem: Exception? = null

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        offsetUs = outputStreamOffsetUs
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }

    /** Comes before a new song, but also after a jump within one. Only [configure] says that it is a new one. */
    override fun handleDiscontinuity() {
        jumped = true
    }

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val unused = songs.lastOrNull()?.takeIf { !it.hasSound }?.also(songs::remove)
        lastConfig = audioSinkConfig
        val song = Song(audioSinkConfig, offsetUs, audioSinkConfig.fadeItem())
        song.jumps = jumped || unused?.jumps == true
        jumped = false
        songs.lastOrNull()?.let { before ->
            before.complete()
            if (before.holds > 0 && song.holds > 0 && before.item != null && song.item != null) song.fadeMs = fadeMs(minOf(before.holds, seconds()), before.item, song.item)
        }
        songs.addLast(song)
        // Right away if nothing is waiting, so that a format that can't be played is reported as today.
        if (songs.size == 1 && tail == null && feeding == null) open(song)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (songs.isEmpty()) configure(checkNotNull(lastConfig)) // After a jump within the song.
        var song = songs.last()
        pumpNow()
        val waits = feeding != null || tail != null || songs.size > 1 || song.chunks.isNotEmpty()
        if (direct === buffer || (song.holds == 0 && !waits && song.gain == 1f && song.wantedGain() == 1f)) {
            if (jumped) out.handleDiscontinuity()
            jumped = false
            song.hasSound = true
            direct = buffer
            if (!out.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)) return false
            direct = null
            return true
        }
        if (songs.sumOf { it.toUs(it.frames) } > songs.maxOf { if (it.holds > 0) it.holds + SPARE_SECONDS else 0 } * 1_000_000L || (song.holds == 0 && waits)) return false

        if (jumped) {
            configure(song.config) // The rest of the song is a piece of its own.
            song = songs.last()
        }
        var timeUs = presentationTimeUs
        if (song.holds > 0) {
            // The silence at the start. After a jump into the song only what is left of it, which usually is nothing.
            val since = song.framesAt((presentationTimeUs - song.offsetUs).coerceAtLeast(0))
            val cut = (song.format.encoderDelay - since).coerceIn(0, (buffer.remaining() / song.frameBytes).toLong())
            buffer.position(buffer.position() + cut.toInt() * song.frameBytes)
            timeUs += song.toUs(cut)
        }
        if (buffer.hasRemaining()) {
            val copy = ByteBuffer.allocateDirect(buffer.remaining()).order(ByteOrder.nativeOrder())
            copy.put(buffer).flip()
            song.add(Chunk(copy, timeUs))
        }
        pumpNow()
        return true
    }

    /** Passes on as much as [out] takes. */
    private fun pump() {
        problem?.let { problem = null; throw it }
        while (feed()) {
            val song = songs.firstOrNull() ?: return
            val next = songs.getOrNull(1)
            when {
                song.chunks.isNotEmpty() && (tail != null || next == null || next.fadeMs == 0L || next.chunks.isEmpty()) -> send(song, song.take())
                song.chunks.isNotEmpty() -> {
                    val before = song.frames - song.framesIn(checkNotNull(next).fadeMs)
                    if (before > 0) send(song, song.take(before)) else startFade(song, next)
                }
                !song.isComplete -> return
                tail != null -> sendTail(song)
                next == null -> if (!sendRest(song)) return
                else -> {
                    val goesOn = song.holds > 0 && next.holds > 0 && next.format.soundsLike(song.format)
                    if (!goesOn && sendRest(song)) continue
                    songs.removeFirst()
                    if (goesOn) { // An album, most of the time. The output stays open, so nothing comes between them.
                        next.converter = song.converter
                        if (next.jumps) out.handleDiscontinuity()
                    } else {
                        open(next)
                    }
                }
            }
        }
    }

    /** For calls from which the player doesn't expect an unknown format. It would end the app; this only ends the song. */
    private fun pumpNow() = try {
        pump()
    } catch (e: AudioSink.ConfigurationException) {
        throw IllegalStateException(e)
    }

    private fun feed(): Boolean {
        if (direct != null) return false
        val chunk = feeding ?: return true
        if (!out.handleBuffer(chunk.data, chunk.timeUs, 1)) return false
        feeding = null
        return true
    }

    private fun open(song: Song) {
        if (song.jumps) out.handleDiscontinuity()
        opened = song
        out.configure(song.outConfig)
    }

    private fun startFade(old: Song, new: Song) {
        val output = checkNotNull(opened)
        tail = Tail(old, output.format)
        songs.removeFirst()
        if (!new.format.soundsLike(output.format)) {
            new.converter = PcmConverter(new.format.sampleRate, new.format.channelCount, output.format.sampleRate, output.format.channelCount)
        }
        out.handleDiscontinuity()
    }

    /** A song's sound in the output's rate and channels, as loud as it should be. */
    private fun Song.render(chunk: Chunk): FloatArray {
        val samples = chunk.data.toFloats(isFloat)
        val wanted = wantedGain()
        if (gain != 1f || wanted != 1f) {
            // When leveling is turned on or off the change is spread over this piece, or it would click.
            val step = (wanted - gain) / (samples.size / format.channelCount)
            for (i in samples.indices) samples[i] *= gain + step * (i / format.channelCount)
            gain = wanted
        }
        endUs = chunk.timeUs + toUs((samples.size / format.channelCount).toLong())
        return converter?.convert(samples) ?: samples
    }

    private fun send(song: Song, chunk: Chunk) {
        if (tail == null && song.converter == null && song.gain == 1f && song.wantedGain() == 1f) {
            feeding = chunk // Not touched at all.
            return
        }
        val samples = song.render(chunk)
        if (samples.isEmpty()) return
        tail?.mixInto(samples)
        feeding = Chunk(samples.toPcm(checkNotNull(opened).isFloat), chunk.timeUs)
    }

    /** Returns how many of the [samples] it reached before it ended. */
    private fun Tail.mixInto(samples: FloatArray): Int {
        var i = 0
        while (i < samples.size && hasMore()) {
            val (old, new) = fadeGains(nextProgress())
            repeat(channels) {
                samples[i] = samples[i] * new + nextSample() * old
                i++
            }
        }
        if (!hasMore()) tail = null
        return i
    }

    /** The new song ended before the old one was gone. That only happens when a file isn't as long as it says. */
    private fun sendTail(song: Song) {
        val left = checkNotNull(tail)
        val samples = FloatArray(PIECE_FRAMES.toInt() * left.channels)
        val size = left.mixInto(samples)
        if (size > 0) sendAtEnd(song, samples.copyOf(size))
    }

    /** What the converter still holds at the end of a song. False when that is nothing. */
    private fun sendRest(song: Song): Boolean {
        val samples = song.converter?.finish() ?: return false
        song.converter = null
        if (samples.isEmpty()) return false
        sendAtEnd(song, samples)
        return true
    }

    private fun sendAtEnd(song: Song, samples: FloatArray) {
        val output = checkNotNull(opened).format
        feeding = Chunk(samples.toPcm(checkNotNull(opened).isFloat), song.endUs)
        song.endUs += samples.size / output.channelCount * 1_000_000L / output.sampleRate
    }

    /** The player asks for this all the time, also while it has nothing new to give. */
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        try {
            pump()
        } catch (e: Exception) {
            problem = e // Here the player doesn't expect one. The next call that may fail reports it.
        }
        return out.getCurrentPositionUs(sourceEnded)
    }

    private val isEmpty get() = feeding == null && direct == null && tail == null && songs.all { it.chunks.isEmpty() }

    override fun hasPendingData() = !isEmpty || out.hasPendingData()

    override fun playToEndOfStream() {
        songs.lastOrNull()?.complete()
        try {
            pumpNow()
        } catch (e: AudioSink.InitializationException) {
            throw IllegalStateException(e)
        }
        if (isEmpty) out.playToEndOfStream()
    }

    override fun isEnded() = isEmpty && songs.all { it.converter == null } && out.isEnded

    override fun flush() {
        clear()
        super.flush()
    }

    override fun reset() {
        clear()
        super.reset()
    }

    private fun clear() {
        songs.clear()
        tail = null
        feeding = null
        direct = null
        jumped = false
        problem = null
    }

    private fun AudioSink.AudioSinkConfig.fadeItem(): FadeItem? {
        val period = mediaPeriodId ?: return null
        val timeline = timeline ?: return null
        val index = timeline.getIndexOfPeriod(period.periodUid)
        if (index == C.INDEX_UNSET) return null
        val window = timeline.getWindow(timeline.getPeriod(index, Timeline.Period()).windowIndex, Timeline.Window())
        return window.mediaItem.toFadeItem(window.durationMs)
    }

    private companion object {
        /** Held on top of the fade, so that the next song has some sound when it starts. */
        const val SPARE_SECONDS = 2
        const val PIECE_FRAMES = 4_096L
    }
}

@OptIn(UnstableApi::class)
private fun AudioSink.AudioSinkConfig.withFormat(format: Format): AudioSink.AudioSinkConfig = AudioSink.AudioSinkConfig.Builder(format)
    .setPreferredBufferSizeOverride(preferredBufferSizeOverride)
    .setOutputChannelMapping(outputChannelMapping)
    .setTimeline(timeline)
    .setMediaPeriodId(mediaPeriodId)
    .build()

@OptIn(UnstableApi::class)
private fun Format.soundsLike(other: Format) =
    sampleRate == other.sampleRate && channelCount == other.channelCount && pcmEncoding == other.pcmEncoding
