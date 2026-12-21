package com.example.musify.media

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.MediaStore.Audio
import android.provider.MediaStore.Video
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads every song and video the app may see from MediaStore. */
class MediaStoreScanner(private val resolver: ContentResolver) {

    suspend fun audio(): List<AudioRow> = query(
        Audio.Media.EXTERNAL_CONTENT_URI,
        arrayOf(
            Audio.Media._ID, Audio.Media.TITLE, Audio.Media.DISPLAY_NAME, Audio.Media.ARTIST, Audio.Media.ARTIST_ID,
            Audio.Media.ALBUM, Audio.Media.ALBUM_ID, Audio.Media.DURATION, Audio.Media.TRACK, Audio.Media.YEAR,
            Audio.Media.DATE_ADDED, Audio.Media.SIZE, Audio.Media.MIME_TYPE, FOLDER_COLUMN,
        ),
        selection = "${Audio.Media.IS_MUSIC} != 0",
        sort = Audio.Media.TITLE,
    ) { c ->
        AudioRow(
            id = c.getLong(0),
            title = c.getString(1),
            displayName = c.getString(2).orEmpty(),
            artist = c.getString(3),
            artistId = c.getLong(4),
            album = c.getString(5),
            albumId = c.getLong(6),
            durationMs = c.getLong(7),
            rawTrack = c.intOrNull(8),
            year = c.intOrNull(9),
            dateAddedSec = c.getLong(10),
            sizeBytes = c.getLong(11),
            mimeType = c.getString(12),
            folder = folder(c.getString(13)),
        )
    }

    suspend fun videos(): List<VideoRow> = query(
        Video.Media.EXTERNAL_CONTENT_URI,
        arrayOf(
            Video.Media._ID, Video.Media.TITLE, Video.Media.DISPLAY_NAME, Video.Media.DURATION, Video.Media.WIDTH,
            Video.Media.HEIGHT, Video.Media.SIZE, Video.Media.DATE_ADDED, Video.Media.MIME_TYPE, FOLDER_COLUMN,
        ),
        selection = null,
        sort = "${Video.Media.DATE_ADDED} DESC",
    ) { c ->
        VideoRow(
            id = c.getLong(0),
            title = c.getString(1),
            displayName = c.getString(2).orEmpty(),
            durationMs = c.getLong(3),
            width = c.getInt(4),
            height = c.getInt(5),
            sizeBytes = c.getLong(6),
            dateAddedSec = c.getLong(7),
            mimeType = c.getString(8),
            folder = folder(c.getString(9)),
        )
    }

    /**
     * Column indices follow [projection]'s order. Without permission MediaStore returns no rows on Android 11+
     * and throws before that; both mean "nothing to show".
     */
    private suspend fun <T> query(
        uri: Uri, projection: Array<String>, selection: String?, sort: String, read: (Cursor) -> T,
    ): List<T> = withContext(Dispatchers.IO) {
        try {
            resolver.query(uri, projection, selection, null, sort)?.use { c ->
                buildList(c.count) { while (c.moveToNext()) add(read(c)) }
            }.orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "No permission to read $uri", e)
            emptyList()
        }
    }

    private fun folder(value: String?) = if (HAS_RELATIVE_PATH) folderOf(value, null) else folderOf(null, value)

    private fun Cursor.intOrNull(i: Int) = if (isNull(i)) null else getInt(i)

    private companion object {
        const val TAG = "MediaStoreScanner"
        val HAS_RELATIVE_PATH = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        @Suppress("DEPRECATION") // DATA is the only way to find the folder before Android 10.
        val FOLDER_COLUMN: String = if (HAS_RELATIVE_PATH) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA
    }
}
