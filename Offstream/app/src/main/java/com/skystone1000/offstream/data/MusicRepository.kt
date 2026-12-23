package com.skystone1000.offstream.data

import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.LibraryItem
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video

/** The id of the Liked playlist. */
const val LIKED_ID = "liked"

/** Everything the screens show. One instance is a snapshot: a new scan or a new like makes a new repository. */
interface MusicRepository {
    /** A song, or a video as a track. */
    fun track(id: String): Track?
    fun video(id: String): Video?
    fun artist(id: String): Artist?

    /** An album, a folder, a genre, Liked or a user playlist. */
    fun collection(id: String): MediaCollection?
    fun tracksOf(collection: MediaCollection): List<Track>

    /** Songs of an album that the settings hide. */
    fun hiddenIn(albumId: String): List<Track>

    /** Whether a song or video that the user has in a playlist isn't on the phone. */
    fun isMissing(id: String): Boolean

    /** The artist's most played songs, at most 5. */
    fun popularTracks(artistId: String): List<Track>
    fun tracksByArtist(artistId: String): List<Track>
    fun discography(artistId: String): List<MediaCollection>

    val allTracks: List<Track>
    val albums: List<MediaCollection>
    val artists: List<Artist>
    val folders: List<MediaCollection>
    val genres: List<MediaCollection>

    /** Liked, then the user's playlists. */
    val playlists: List<MediaCollection>
    val quickPicks: List<MediaCollection>
    val recentlyPlayed: List<MediaCollection>

    /** Albums, the one with the newest file first. */
    val recentlyAdded: List<MediaCollection>
    val topArtists: List<Artist>

    /** Everything in Your Library, genres only when saved: saved items first, then the most recently played, then by title. */
    val library: List<LibraryItem>

    /** Newest first. */
    val videos: List<Video>

    /** False when only the bundled demo song and video are there. */
    val hasDeviceMedia: Boolean

    fun search(query: String): SearchResults
}

data class SearchResults(
    val query: String,
    val artists: List<Artist> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val albums: List<MediaCollection> = emptyList(),
    val playlists: List<MediaCollection> = emptyList(),
    val videos: List<Video> = emptyList(),
) {
    val isEmpty get() = artists.isEmpty() && tracks.isEmpty() && albums.isEmpty() && playlists.isEmpty() && videos.isEmpty()

    /** The first [limit] of each kind, for the page that shows them all: a long list must not push the others out of sight. */
    fun top(limit: Int) = copy(
        artists = artists.take(limit), tracks = tracks.take(limit), albums = albums.take(limit),
        playlists = playlists.take(limit), videos = videos.take(limit),
    )

    /** The best single match: an artist whose name starts with the query, else the first artist. */
    val topArtist: Artist? get() = artists.firstOrNull { it.name.startsWith(query, ignoreCase = true) } ?: artists.firstOrNull()
}
