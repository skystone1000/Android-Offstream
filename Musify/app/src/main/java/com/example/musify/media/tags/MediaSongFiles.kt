package com.example.musify.media.tags

import android.content.ContentResolver
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream

/** The phone's songs. Writing to one needs Android's permission for just that song, or a [SecurityException] follows. */
class MediaSongFiles(private val resolver: ContentResolver, private val workDir: File) : SongFiles {
    override fun size(uri: String): Long =
        (resolver.openAssetFileDescriptor(Uri.parse(uri), "r") ?: throw FileNotFoundException(uri)).use { it.length }

    override fun read(uri: String): InputStream = resolver.openInputStream(Uri.parse(uri)) ?: throw FileNotFoundException(uri)

    override fun replace(uri: String, with: File) {
        val descriptor = resolver.openFileDescriptor(Uri.parse(uri), "rw") ?: throw FileNotFoundException(uri)
        ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { out ->
            val length = with.inputStream().use { it.copyTo(out, bufferSize = 256 * 1024) }
            out.channel.truncate(length) // Or the end of a longer old file would stay.
            out.fd.sync()
        }
    }

    override fun freeBytes(): Long = generateSequence(workDir) { it.parentFile }.first { it.exists() }.usableSpace

    /** Goes up each time Android reads the song's tags again. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun generations(uris: List<String>): Map<String, Long> = uris.associateWith { uri ->
        resolver.query(Uri.parse(uri), arrayOf(MediaStore.MediaColumns.GENERATION_MODIFIED), null, null, null)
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
    }
}
