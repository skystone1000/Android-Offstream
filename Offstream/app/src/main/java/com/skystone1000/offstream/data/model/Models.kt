package com.skystone1000.offstream.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.skystone1000.offstream.media.SubtitleFile
import com.skystone1000.offstream.ui.theme.OffstreamColors

@Immutable
data class Artist(
    val id: String,
    val name: String,
    val color: Color,
    val trackCount: Int,
    val artworkUri: String? = null,
)

/** Something that can be queued: a song, or a video seen as a track ([Video.asTrack]). */
@Immutable
data class Track(
    val id: String,
    val title: String,
    val artistIds: List<String>,
    val artistNames: String,
    val collectionId: String,
    val color: Color,
    val durationMs: Long,
    val plays: Long = 0,
    val uri: String = "",
    val albumTitle: String = "",
    val trackNumber: Int? = null,
    val year: Int? = null,
    val dateAddedSec: Long = 0,
    val folder: String = "",
    val isVideo: Boolean = false,
    val artworkUri: String? = null,
    val mimeType: String? = null,
    /** The `.lrc` file next to the song. */
    val lyricsUri: String? = null,
    /** The subtitle files next to the video. */
    val subtitles: List<SubtitleFile> = emptyList(),
    /** As the file's tag has it, maybe several in one. */
    val genre: String? = null,
    /** 1 as well when the file doesn't say, or the album has only one. */
    val discNumber: Int = 1,
)

enum class CollectionType(val label: String) { Album("Album"), Playlist("Playlist"), Folder("Folder"), Genre("Genre") }

/** An album, a playlist, a folder or a genre: all are an ordered list of tracks with a cover. */
@Immutable
data class MediaCollection(
    val id: String,
    val type: CollectionType,
    val title: String,
    val description: String,
    val owner: String,
    val color: Color,
    val trackIds: List<String>,
    val year: Int? = null,
    val artistId: String? = null,
    val artworkUri: String? = null,
    /** Made by the user, so it can be renamed, reordered and deleted. */
    val isUserPlaylist: Boolean = false,
    /** How many of its songs and videos aren't on the phone. They aren't in [trackIds]. */
    val missing: Int = 0,
    val missingVideos: Int = 0,
)

/** Something in Your Library. */
@Immutable
sealed interface LibraryItem {
    val id: String
    val title: String
    val color: Color
    val artworkUri: String?
    val pinned: Boolean

    data class OfCollection(val collection: MediaCollection, override val pinned: Boolean = false) : LibraryItem {
        override val id get() = collection.id
        override val title get() = collection.title
        override val color get() = collection.color
        override val artworkUri get() = collection.artworkUri
    }

    data class OfArtist(val artist: Artist, override val pinned: Boolean = false) : LibraryItem {
        override val id get() = artist.id
        override val title get() = artist.name
        override val color get() = artist.color
        override val artworkUri get() = artist.artworkUri
    }
}

/** One time-synced lyric line. */
@Immutable
data class LyricLine(val timeMs: Long, val text: String)

@Immutable
data class Video(
    val id: String,
    val title: String,
    val uri: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val folder: String,
    val dateAddedSec: Long,
    val color: Color,
    val mimeType: String? = null,
    val subtitles: List<SubtitleFile> = emptyList(),
)

/** How much of the video was watched, 0..1, from the saved resume positions. */
fun Video.watched(positions: Map<String, Long>): Float =
    if (durationMs > 0) ((positions[id] ?: 0L).toFloat() / durationMs).coerceIn(0f, 1f) else 0f

/** The video as a queue item. Its folder stands in for the artist and the album. */
fun Video.asTrack() = Track(
    id = id,
    title = title,
    artistIds = emptyList(),
    artistNames = folderName(folder),
    collectionId = "f:$folder",
    color = color,
    durationMs = durationMs,
    uri = uri,
    dateAddedSec = dateAddedSec,
    folder = folder,
    isVideo = true,
    artworkUri = uri,
    mimeType = mimeType,
    subtitles = subtitles,
)

/** The last part of a folder path: "Rock" for "Music/Rock/". */
fun folderName(folder: String): String = folder.trim('/').substringAfterLast('/').ifEmpty { "Internal storage" }

/** The generated-cover color of an item without artwork; always the same for the same [key]. */
fun paletteColor(key: String): Color = OffstreamColors.Covers[key.hashCode().mod(OffstreamColors.Covers.size)]

/** 4:07, or 1:02:09 from an hour up. */
fun Long.formatDuration(): String {
    val total = (this / 1000).coerceAtLeast(0)
    val (hours, minutes, seconds) = Triple(total / 3600, total / 60 % 60, total % 60)
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
}

/** "1 song", "3 songs". */
fun Int.counted(one: String, many: String = one + "s"): String = if (this == 1) "1 $one" else "%,d $many".format(this)

/** 1,400,000 → "1.4 MB". */
fun Long.formatFileSize(): String = when {
    this >= 1_000_000_000 -> "%.1f GB".format(this / 1e9)
    this >= 1_000_000 -> "%.0f MB".format(this / 1e6)
    else -> "%.0f KB".format(this / 1e3)
}
