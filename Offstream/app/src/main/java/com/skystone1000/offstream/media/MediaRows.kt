package com.skystone1000.offstream.media

import com.skystone1000.offstream.userdata.PhoneFiles
import com.skystone1000.offstream.userdata.StoredFile
import com.skystone1000.offstream.userdata.StoredGroup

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
    /** When the file was last written to. */
    val modifiedSec: Long = 0,
)

/**
 * The uri under which the artwork of a file is kept: the file's own, with the time of its last change behind a #. So a new cover has a new uri,
 * and nothing that remembers covers by it has to be told. [ArtworkLoader] leaves the time out when it opens the file.
 */
fun artworkUriOf(uri: String, modifiedSec: Long): String = if (modifiedSec > 0) "$uri#$modifiedSec" else uri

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

/** MediaStore's TRACK is `disc * 1000 + track`. Returns the disc, which is 1 when there is none. */
fun discNumberOf(raw: Int?): Int = ((raw ?: 0) / 1000).coerceAtLeast(1)

/** The track in MediaStore's TRACK, or null when there is none. */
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

/** A tag's text, or null when the file has none. */
internal fun known(value: String?): String? = value?.trim()?.takeUnless { it.isEmpty() || it == "<unknown>" }

internal fun titleOf(title: String?, displayName: String): String =
    known(title) ?: displayName.substringBeforeLast('.').ifBlank { displayName }.ifBlank { "Untitled" }

/** What a scan says about which file every id stands for. The demo media comes with the app and has the same ids everywhere. */
fun phoneFilesOf(
    version: String, audio: List<AudioRow>, video: List<VideoRow>, readsAudio: Boolean = true, readsAllVideos: Boolean = true,
): PhoneFiles {
    val songs = audio.filter { it.uri == null && it.id >= 0 }
    val files = LinkedHashMap<String, StoredFile>()
    songs.forEach { files["t${it.id}"] = StoredFile(it.folder, it.displayName, titleOf(it.title, it.displayName), known(it.artist).orEmpty(), it.durationMs) }
    video.filter { it.uri == null && it.id >= 0 }.forEach { files["v${it.id}"] = StoredFile(it.folder, it.displayName, titleOf(it.title, it.displayName), "", it.durationMs) }
    val groups = LinkedHashMap<String, StoredGroup>()
    songs.groupBy { it.albumId }.forEach { (id, rows) ->
        groups["al$id"] = StoredGroup(known(rows.first().album).orEmpty(), rows.groupingBy { known(it.artist).orEmpty() }.eachCount().maxBy { it.value }.key)
    }
    songs.forEach { groups.getOrPut("ar${it.artistId}") { StoredGroup("", known(it.artist).orEmpty()) } }
    return PhoneFiles(version, files, groups, readsAudio, readsAllVideos)
}
