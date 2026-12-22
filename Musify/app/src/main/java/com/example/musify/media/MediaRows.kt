package com.example.musify.media

/**
 * One song as MediaStore describes it, before any clean-up. [uri] is null for MediaStore rows, whose uri comes
 * from the id; only the bundled demo rows set it.
 */
data class AudioRow(
    val id: Long,
    val title: String?,
    val displayName: String,
    val artist: String?,
    val artistId: Long,
    val album: String?,
    val albumId: Long,
    val durationMs: Long,
    val rawTrack: Int?,
    val year: Int?,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val mimeType: String?,
    val folder: String,
    val uri: String? = null,
    /** As the file's tag has it: maybe several genres, see [genresOf]. */
    val genre: String? = null,
)

/** One video as MediaStore describes it. */
data class VideoRow(
    val id: Long,
    val title: String?,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val mimeType: String?,
    val folder: String,
    val uri: String? = null,
)

/** MediaStore's TRACK is `disc * 1000 + track`. Returns the track, or null when there is none. */
fun trackNumberOf(raw: Int?): Int? = raw?.takeIf { it > 0 }?.let { it % 1000 }?.takeIf { it > 0 }

/**
 * The folder of a file, relative to its storage volume, with a trailing slash ("Music/Rock/"). Empty for a file
 * in the volume's root. [relativePath] exists on Android 10+, [dataPath] is the full path used before that.
 */
fun folderOf(relativePath: String?, dataPath: String?): String {
    if (relativePath != null) return relativePath.trimStart('/')
    if (dataPath == null) return ""
    val volume = Regex("^/storage/(emulated/\\d+|[^/]+)/").find(dataPath)?.value ?: "/"
    return dataPath.removePrefix(volume).substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
}
