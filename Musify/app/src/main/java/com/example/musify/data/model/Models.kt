package com.example.musify.data.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class Artist(
    val id: String,
    val name: String,
    val color: Color,
    val monthlyListeners: Long,
)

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
    val explicit: Boolean = false,
)

enum class CollectionType(val label: String) { Album("Album"), Playlist("Playlist") }

/** An album or a playlist: both are an ordered list of tracks with a cover and an owner. */
@Immutable
data class MediaCollection(
    val id: String,
    val type: CollectionType,
    val title: String,
    val description: String,
    val owner: String,
    val ownerIsMusify: Boolean,
    val color: Color,
    val trackIds: List<String>,
    val saves: Long = 0,
    val year: Int? = null,
    val artistId: String? = null,
)

/** A colored Search tile. */
@Immutable
data class Category(val title: String, val color: Color, val artColor: Color, val darkText: Boolean = false)

/** Something in Your Library. */
@Immutable
sealed interface LibraryItem {
    val id: String
    val title: String
    val color: Color
    val pinned: Boolean
    val downloaded: Boolean

    data class OfCollection(
        val collection: MediaCollection,
        override val pinned: Boolean = false,
        override val downloaded: Boolean = false,
    ) : LibraryItem {
        override val id get() = collection.id
        override val title get() = collection.title
        override val color get() = collection.color
    }

    data class OfArtist(
        val artist: Artist,
        override val pinned: Boolean = false,
        override val downloaded: Boolean = false,
    ) : LibraryItem {
        override val id get() = artist.id
        override val title get() = artist.name
        override val color get() = artist.color
    }
}

/** One time-synced lyric line. */
@Immutable
data class LyricLine(val timeMs: Long, val text: String)

/** A video in the Videos screen's "Up next" list. */
@Immutable
data class Video(val id: String, val title: String, val artist: String, val length: String, val color: Color)

fun Long.formatDuration(): String {
    val totalSeconds = (this / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

fun Long.formatCount(): String = "%,d".format(this)
