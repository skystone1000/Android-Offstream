package com.example.musify.data

import com.example.musify.data.model.Artist
import com.example.musify.data.model.Category
import com.example.musify.data.model.CollectionType
import com.example.musify.data.model.LibraryItem
import com.example.musify.data.model.LyricLine
import com.example.musify.data.model.MediaCollection
import com.example.musify.data.model.Track
import com.example.musify.data.model.Video

/**
 * Where screens get music from. Phase 1 serves the in-memory [SampleCatalog]; phase 3 adds a
 * remote, royalty-free catalog behind the same interface (docs/plans/plan_1_compose-revamp.md §5).
 */
interface MusicRepository {
    fun track(id: String): Track?
    fun artist(id: String): Artist?
    fun collection(id: String): MediaCollection?
    fun tracksOf(collection: MediaCollection): List<Track>
    fun popularTracks(artistId: String): List<Track>
    fun discography(artistId: String): List<MediaCollection>

    val quickPicks: List<MediaCollection>
    val jumpBackIn: List<MediaCollection>
    val madeForYou: List<MediaCollection>
    val popularArtists: List<Artist>
    val startBrowsing: List<Category>
    val categories: List<Category>
    val library: List<LibraryItem>
    val videos: List<Video>

    fun lyrics(trackId: String): List<LyricLine>
    fun search(query: String): SearchResults
}

data class SearchResults(
    val query: String,
    val artists: List<Artist>,
    val tracks: List<Track>,
    val albums: List<MediaCollection>,
    val playlists: List<MediaCollection>,
) {
    val isEmpty get() = artists.isEmpty() && tracks.isEmpty() && albums.isEmpty() && playlists.isEmpty()

    /** The best single match: an artist whose name starts with the query, else the first track. */
    val topArtist: Artist? get() = artists.firstOrNull { it.name.startsWith(query, ignoreCase = true) } ?: artists.firstOrNull()
}

class SampleMusicRepository(private val catalog: SampleCatalog = SampleCatalog) : MusicRepository {
    override fun track(id: String) = catalog.tracks.firstOrNull { it.id == id }
    override fun artist(id: String) = catalog.artists.firstOrNull { it.id == id }
    override fun collection(id: String) = catalog.collections.firstOrNull { it.id == id }
    override fun tracksOf(collection: MediaCollection) = collection.trackIds.mapNotNull(::track)
    override fun popularTracks(artistId: String) =
        catalog.tracks.filter { artistId in it.artistIds }.sortedByDescending { it.plays }.take(5)
    override fun discography(artistId: String) =
        catalog.collections.filter { it.type == CollectionType.Album && it.artistId == artistId }

    override val quickPicks get() = catalog.quickPickIds.mapNotNull(::collection)
    override val jumpBackIn get() = catalog.jumpBackInIds.mapNotNull(::collection)
    override val madeForYou get() = catalog.madeForYouIds.mapNotNull(::collection)
    override val popularArtists get() = catalog.artists
    override val startBrowsing get() = catalog.startBrowsing
    override val categories get() = catalog.categories
    override val library get() = catalog.library(this)
    override val videos get() = catalog.videos

    override fun lyrics(trackId: String) = catalog.lyrics

    override fun search(query: String): SearchResults {
        val q = query.trim()
        if (q.isEmpty()) return SearchResults(q, emptyList(), emptyList(), emptyList(), emptyList())
        fun String.hit() = contains(q, ignoreCase = true)
        return SearchResults(
            query = q,
            artists = catalog.artists.filter { it.name.hit() },
            tracks = catalog.tracks.filter { it.title.hit() || it.artistNames.hit() },
            albums = catalog.collections.filter { it.type == CollectionType.Album && (it.title.hit() || it.owner.hit()) },
            playlists = catalog.collections.filter { it.type == CollectionType.Playlist && it.title.hit() },
        )
    }
}
