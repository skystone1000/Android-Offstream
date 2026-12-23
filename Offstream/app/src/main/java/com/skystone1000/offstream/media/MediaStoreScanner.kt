package com.skystone1000.offstream.media

import android.content.ContentResolver
import android.content.ContentUris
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

    suspend fun audio(): List<AudioRow> {
        if (HAS_GENRE_COLUMN) return songs(arrayOf(Audio.Media.GENRE)) { it.getString(GENRE_INDEX) }
        val genres = scanOr(emptyMap()) { genresBySong() }
        return songs(emptyArray()) { genres[it.getLong(0)] }
    }

    private suspend fun songs(genreColumn: Array<String>, genre: (Cursor) -> String?): List<AudioRow> = query(
        Audio.Media.EXTERNAL_CONTENT_URI,
        arrayOf(
            Audio.Media._ID, Audio.Media.TITLE, Audio.Media.DISPLAY_NAME, Audio.Media.ARTIST, Audio.Media.ARTIST_ID,
            Audio.Media.ALBUM, Audio.Media.ALBUM_ID, Audio.Media.DURATION, Audio.Media.TRACK, Audio.Media.YEAR,
            Audio.Media.DATE_ADDED, Audio.Media.SIZE, Audio.Media.MIME_TYPE, FOLDER_COLUMN, Audio.Media.DATE_MODIFIED,
        ) + genreColumn,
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
            modifiedSec = c.getLong(14),
            genre = genre(c),
        )
    }

    /** Song id to genre names. Before Android 11 a song's row doesn't say its genre; each genre lists its songs instead. */
    private suspend fun genresBySong(): Map<Long, String> {
        val genres = query(Audio.Genres.EXTERNAL_CONTENT_URI, arrayOf(Audio.Genres._ID, Audio.Genres.NAME), null, Audio.Genres.NAME) {
            it.getLong(0) to it.getString(1).orEmpty()
        }
        val bySong = HashMap<Long, String>()
        for ((id, name) in genres) {
            query(Audio.Genres.Members.getContentUri("external", id), arrayOf(Audio.Genres.Members.AUDIO_ID), null, Audio.Genres.Members.AUDIO_ID) { it.getLong(0) }
                .forEach { song -> bySong.merge(song, name) { a, b -> "$a;$b" } }
        }
        return bySong
    }

    /** Every lyrics and subtitle file, by its extension: a media type for them only exists from Android 11. */
    suspend fun sidecars(): List<SidecarRow> {
        val files = MediaStore.Files.getContentUri("external")
        return query(
            files,
            arrayOf(MediaStore.Files.FileColumns._ID, NAME_COLUMN, FOLDER_COLUMN),
            selection = Sidecars.EXTENSIONS.joinToString(" OR ") { "$NAME_COLUMN LIKE '%.$it'" },
            sort = NAME_COLUMN,
        ) { c ->
            SidecarRow(ContentUris.withAppendedId(files, c.getLong(0)).toString(), c.getString(1).orEmpty().substringAfterLast('/'), folder(c.getString(2)))
        }
    }

    /** Every playlist file, by its extension: Android has several types for them. */
    suspend fun playlistFiles(): List<PlaylistFile> {
        val files = MediaStore.Files.getContentUri("external")
        return query(
            files,
            arrayOf(MediaStore.Files.FileColumns._ID, NAME_COLUMN, FOLDER_COLUMN),
            selection = "$NAME_COLUMN LIKE '%.m3u' OR $NAME_COLUMN LIKE '%.m3u8'",
            sort = "$NAME_COLUMN COLLATE NOCASE",
        ) { c ->
            PlaylistFile(ContentUris.withAppendedId(files, c.getLong(0)).toString(), c.getString(1).orEmpty().substringAfterLast('/'), folder(c.getString(2)))
        }
    }

    /** Where each song and video is right now, by its id in Offstream. For other players, which only know paths. */
    @Suppress("DEPRECATION") // DATA may not be a way to open files any more, but it still says where they are.
    suspend fun paths(): Map<String, String> {
        val paths = HashMap<String, String>()
        for ((uri, prefix) in listOf(Audio.Media.EXTERNAL_CONTENT_URI to "t", Video.Media.EXTERNAL_CONTENT_URI to "v")) {
            query(uri, arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATA), null, MediaStore.MediaColumns._ID) { c ->
                "$prefix${c.getLong(0)}" to c.getString(1)
            }.forEach { (id, path) -> if (path != null) paths[id] = path }
        }
        return paths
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
        val HAS_GENRE_COLUMN = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

        /** Right after the columns every version reads. */
        const val GENRE_INDEX = 15

        @Suppress("DEPRECATION") // DATA is the only way to find the folder before Android 10.
        val FOLDER_COLUMN: String = if (HAS_RELATIVE_PATH) MediaStore.MediaColumns.RELATIVE_PATH else MediaStore.MediaColumns.DATA

        /** Old versions don't always fill in the name of a file that isn't media; the path ends with it. */
        val NAME_COLUMN: String = if (HAS_RELATIVE_PATH) MediaStore.MediaColumns.DISPLAY_NAME else FOLDER_COLUMN
    }
}
