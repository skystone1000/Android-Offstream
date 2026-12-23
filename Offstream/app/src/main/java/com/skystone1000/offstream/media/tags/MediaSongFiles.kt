package com.skystone1000.offstream.media.tags

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.ByteBuffer

/** The phone's songs. Writing to one needs Android's permission for just that song, or a [SecurityException] follows. */
class MediaSongFiles(private val resolver: ContentResolver, private val workDir: File) : SongFiles {
    override fun read(uri: String): InputStream = resolver.openInputStream(uri.toUri()) ?: throw FileNotFoundException(uri)

    override fun open(uri: String): SongFile = OpenSong(resolver.openFileDescriptor(uri.toUri(), "rw") ?: throw FileNotFoundException(uri))

    private class OpenSong(private val descriptor: ParcelFileDescriptor) : SongFile {
        private val input = FileInputStream(descriptor.fileDescriptor).channel
        private val output = FileOutputStream(descriptor.fileDescriptor)
        override val size get() = input.size()

        override fun read() = object : InputStream() {
            private var at = 0L
            override fun read(): Int = ByteArray(1).let { if (read(it, 0, 1) < 0) -1 else it[0].toInt() and 0xFF }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
                input.read(ByteBuffer.wrap(bytes, offset, length), at).also { if (it > 0) at += it }
        }

        override fun replace(with: File) {
            output.channel.position(0)
            val length = with.inputStream().use { it.copyTo(output, BUFFER) }
            output.channel.truncate(length) // Or the end of a longer old file would stay.
            output.fd.sync()
        }

        override fun close() = descriptor.close()
    }

    @SuppressLint("UsableSpace") // What Android could free by emptying caches doesn't count: better too careful here.
    override fun freeBytes(): Long = generateSequence(workDir) { it.parentFile }.first { it.exists() }.usableSpace

    /** Goes up each time Android reads the song's tags again. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun generations(uris: List<String>): Map<String, Long> = uris.associateWith { uri ->
        resolver.query(uri.toUri(), arrayOf(MediaStore.MediaColumns.GENERATION_MODIFIED), null, null, null)
            ?.use { if (it.moveToFirst()) it.getLong(0) else null } ?: 0
    }

    /** Waits until Android has read the songs again since [before], but not for long. */
    @RequiresApi(Build.VERSION_CODES.R)
    suspend fun awaitScan(before: Map<String, Long>) {
        withTimeoutOrNull(SCAN_TIMEOUT_MS) {
            while (withContext(Dispatchers.IO) { generations(before.keys.toList()).any { (uri, now) -> now == before[uri] } }) delay(100)
        }
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 5_000L
        const val BUFFER = 256 * 1024
    }
}
