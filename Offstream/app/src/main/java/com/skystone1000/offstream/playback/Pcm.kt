package com.skystone1000.offstream.playback

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns sound into another sample rate and number of channels, piece by piece. Samples are floats, frame by frame.
 * Media3 has a converter too, but it adds noise that can be heard.
 */
class PcmConverter(private val fromRate: Int, private val fromChannels: Int, private val toRate: Int, private val toChannels: Int) {
    private val divisor = gcd(fromRate, toRate)
    private val step = fromRate / divisor
    private val phases = toRate / divisor

    /** Below 1 when the rate gets lower: everything above what that rate can hold is cut off. */
    private val cutoff = minOf(1.0, toRate.toDouble() / fromRate) * PASS
    private val reach = ceil(ZERO_CROSSINGS / cutoff).toInt()
    private val filters: Array<FloatArray?> = arrayOfNulls(phases)

    /** What was given but is still needed, in the new channels. It starts with silence, so the first sample has neighbours. */
    private var held = FloatArray(if (fromRate == toRate) 0 else (reach - 1) * toChannels)
    private var heldFrames = if (fromRate == toRate) 0 else reach - 1

    /** Where the next new frame is: between the frames [index] and [index] + 1 of what was given, [phase] / [phases] of the way. */
    private var index = 0L
    private var phase = 0

    /** Which given frame is the first in [held]. */
    private var firstHeld = -(reach - 1).toLong()
    private var framesIn = 0L
    private var framesOut = 0L

    fun convert(samples: FloatArray): FloatArray {
        val mixed = withChannels(samples, fromChannels, toChannels)
        if (fromRate == toRate) return mixed
        framesIn += mixed.size / toChannels
        return resample(mixed, Long.MAX_VALUE)
    }

    /** The end of the sound, which [convert] held back because it needs what comes after it. */
    fun finish(): FloatArray {
        if (fromRate == toRate || framesIn == 0L) return FloatArray(0)
        val length = (framesIn * toRate + fromRate - 1) / fromRate
        return resample(FloatArray((reach + 1) * toChannels), length)
    }

    private fun resample(more: FloatArray, upTo: Long): FloatArray {
        val frames = heldFrames + more.size / toChannels
        val all = FloatArray(frames * toChannels)
        held.copyInto(all, 0, 0, heldFrames * toChannels)
        more.copyInto(all, heldFrames * toChannels)

        // The last frame that has all its neighbours is reach frames before the end.
        val lastIndex = firstHeld + frames - 1 - reach
        val possible = if (lastIndex < index) 0 else (((lastIndex - index + 1) * phases - phase + step - 1) / step).toInt()
        val count = minOf(possible.toLong(), upTo - framesOut).coerceAtLeast(0).toInt()
        val out = FloatArray(count * toChannels)
        for (n in 0 until count) {
            val filter = filters[phase] ?: filterFor(phase).also { filters[phase] = it }
            val start = ((index - (reach - 1) - firstHeld) * toChannels).toInt()
            for (c in 0 until toChannels) {
                var sum = 0f
                var i = start + c
                for (tap in filter) {
                    sum += tap * all[i]
                    i += toChannels
                }
                out[n * toChannels + c] = sum
            }
            phase += step
            index += phase / phases
            phase %= phases
        }
        framesOut += count

        val drop = (index - (reach - 1) - firstHeld).coerceIn(0, frames.toLong()).toInt()
        held = all.copyOfRange(drop * toChannels, frames * toChannels)
        heldFrames = frames - drop
        firstHeld += drop
        return out
    }

    /** A sinc in a Kaiser window, for a new frame that lies [phase] / [phases] after a given one. */
    private fun filterFor(phase: Int): FloatArray {
        val shift = phase.toDouble() / phases
        val taps = DoubleArray(2 * reach) { tap ->
            val t = tap - (reach - 1) - shift
            val x = PI * t * cutoff
            val window = 1 - (t / reach) * (t / reach)
            if (window <= 0) 0.0 else (if (abs(x) < 1e-9) 1.0 else sin(x) / x) * bessel(KAISER * sqrt(window))
        }
        val sum = taps.sum()
        return FloatArray(taps.size) { (taps[it] / sum).toFloat() }
    }

    private companion object {
        /** How much of what the lower rate can hold passes: up to 20 kHz at 44.1 kHz. */
        const val PASS = 0.95
        const val ZERO_CROSSINGS = 48
        const val KAISER = 9.0
    }
}

private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

/** The modified Bessel function I0, which the Kaiser window is made of. */
private fun bessel(x: Double): Double {
    var sum = 1.0
    var term = 1.0
    var k = 1
    while (term > sum * 1e-12) {
        term *= (x / (2 * k)) * (x / (2 * k))
        sum += term
        k++
    }
    return sum
}

private fun withChannels(samples: FloatArray, from: Int, to: Int): FloatArray {
    if (from == to) return samples
    val frames = samples.size / from
    val out = FloatArray(frames * to)
    for (f in 0 until frames) {
        val at = f * from
        for (c in 0 until to) {
            out[f * to + c] = when {
                from == 1 -> samples[at]
                to == 1 -> { var sum = 0f; for (i in 0 until from) sum += samples[at + i]; sum / from }
                to == 2 -> toStereo(samples, at, from, c)
                c < from -> samples[at + c]
                else -> 0f
            }
        }
    }
    return out
}

/** Android's order of channels: left, right, center, bass, then pairs of left and right. The bass channel is left out. */
private fun toStereo(samples: FloatArray, at: Int, channels: Int, side: Int): Float {
    var sum = samples[at + side]
    var weight = 1f
    if (channels != 4) { // Four channels are two in front and two at the back.
        sum += HALF_POWER * samples[at + 2]
        weight += HALF_POWER
    }
    for (i in (if (channels == 4) 2 else 4) until channels) {
        if (i % 2 == side) {
            sum += HALF_POWER * samples[at + i]
            weight += HALF_POWER
        }
    }
    return sum / weight
}

private const val HALF_POWER = 0.70710677f

/** 16-bit or float sound, as the player decodes it, as floats from -1 to 1. */
fun ByteBuffer.toFloats(isFloat: Boolean): FloatArray =
    if (isFloat) FloatArray(remaining() / Float.SIZE_BYTES).also { slice().order(order()).asFloatBuffer().get(it) }
    else slice().order(order()).asShortBuffer().let { shorts -> FloatArray(shorts.remaining()) { shorts[it] / 32_768f } }

/** The other way round. What is too loud is cut off. */
fun FloatArray.toPcm(isFloat: Boolean): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(size * if (isFloat) Float.SIZE_BYTES else Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
    if (isFloat) for (sample in this) buffer.putFloat(sample.coerceIn(-1f, 1f))
    else for (sample in this) buffer.putShort((sample * 32_768f).roundToInt().coerceIn(-32_768, 32_767).toShort())
    buffer.flip()
    return buffer
}
