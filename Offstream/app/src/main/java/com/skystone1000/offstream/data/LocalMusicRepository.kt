package com.skystone1000.offstream.data

import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.LibraryItem
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.paletteColor
import com.skystone1000.offstream.media.MediaIndex
import com.skystone1000.offstream.media.SubtitleFile
import com.skystone1000.offstream.media.subtitleFile
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.userdata.UserData
import com.skystone1000.offstream.userdata.isVideoId

/**
 * The device's media ([index]) combined with what the user did with it ([user]). Pure and immutable. Ids that
 * can't be found are skipped, not removed, so they come back when their file does.
 */
class LocalMusicRepository(private val index: MediaIndex, private val user: UserData) : MusicRepository {
    /** Works out the lists the screens open with, so the main thread doesn't have to. */
    fun prepare() {
        quickPicks; topArtists; library; hasDeviceMedia
    }

    override fun track(id: String) = index.track(id)?.withPicked()
    override fun video(id: String) = index.video(id)?.withPicked()
    override fun artist(id: String) = index.artist(id)
    override fun tracksOf(collection: MediaCollection) = index.tracksOf(collection).map { it.withPicked() }
    override fun hiddenIn(albumId: String) = index.hiddenIn(albumId)
    override fun isMissing(id: String) = index.isMissing(id)
    override fun tracksByArtist(artistId: String) = index.tracksByArtist(artistId)
    override fun discography(artistId: String) = index.albumsByArtist(artistId)

    override fun collection(id: String) = index.collection(id) ?: playlists.firstOrNull { it.id == id }

    override fun popularTracks(artistId: String): List<Track> = index.tracksByArtist(artistId)
        .map { it.copy(plays = plays(it.id).toLong()) }
        .sortedByDescending { it.plays } // stable: equal counts stay in title order
        .take(5)

    override val allTracks get() = index.tracks
    override val albums get() = index.albums
    override val artists get() = index.artists
    override val folders get() = index.folders
    override val genres get() = index.genres
    override val videos by lazy { if (user.subtitles.isEmpty()) index.videos else index.videos.map { it.withPicked() } }

    override val playlists: List<MediaCollection> by lazy {
        val liked = playlist(LIKED_ID, "Liked", user.likedTrackIds).copy(color = OffstreamColors.Cobalt, artworkUri = null)
        listOf(liked) + user.playlists.map { playlist(it.id, it.name, it.trackIds).copy(isUserPlaylist = true) }
    }

    override val recentlyPlayed by lazy { user.recentCollectionIds.mapNotNull(::collection).take(10) }

    override val recentlyAdded by lazy {
        index.albums.sortedByDescending { album -> index.tracksOf(album).maxOf { it.dateAddedSec } }.take(10)
    }

    override val quickPicks by lazy { (playlists.take(1) + recentlyPlayed + recentlyAdded).distinctBy { it.id }.take(8) }

    override val topArtists by lazy {
        val playsByArtist = HashMap<String, Int>()
        index.tracks.forEach { t -> t.artistIds.forEach { playsByArtist.merge(it, plays(t.id), Int::plus) } }
        index.artists.sortedWith(compareByDescending<Artist> { playsByArtist[it.id] ?: 0 }.thenByDescending { it.trackCount }).take(10)
    }

    override val library: List<LibraryItem> by lazy {
        val saved = user.savedIds.toSet() + LIKED_ID
        val recency = user.recentCollectionIds.withIndex().associate { (i, id) -> id to i }
        val items = playlists.map { LibraryItem.OfCollection(it, it.id in saved) } +
            index.albums.map { LibraryItem.OfCollection(it, it.id in saved) } +
            index.artists.map { LibraryItem.OfArtist(it, it.id in saved) } +
            index.folders.map { LibraryItem.OfCollection(it, it.id in saved) } +
            index.genres.filter { it.id in saved }.map { LibraryItem.OfCollection(it, pinned = true) }
        items.sortedWith(
            compareByDescending<LibraryItem> { it.id == LIKED_ID }
                .thenByDescending { it.pinned }
                .thenBy { recency[it.id] ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title },
        )
    }

    override val hasDeviceMedia by lazy {
        index.tracks.any { !DemoMedia.isDemo(it.id) } || index.videos.any { !DemoMedia.isDemo(it.id) }
    }

    override fun search(query: String): SearchResults {
        val results = index.search(query)
        if (results.query.isEmpty()) return results
        return results.copy(
            playlists = playlists.filter { it.title.contains(results.query, ignoreCase = true) },
            videos = results.videos.map { it.withPicked() },
        )
    }

    private fun Track.withPicked() = if (id in user.subtitles) copy(subtitles = subtitles.plusPicked(id)) else this
    private fun Video.withPicked() = if (id in user.subtitles) copy(subtitles = subtitles.plusPicked(id)) else this

    /** The files the user added go first. One that is listed anyway isn't repeated. */
    private fun List<SubtitleFile>.plusPicked(videoId: String): List<SubtitleFile> {
        val picked = user.subtitles[videoId].orEmpty().mapNotNull { subtitleFile(it.uri, it.name, picked = true) }
        return picked + filterNot { found -> picked.any { it.label.equals(found.label, ignoreCase = true) } }
    }

    private fun plays(id: String) = user.playCounts[id] ?: 0

    private fun playlist(id: String, title: String, ids: List<String>): MediaCollection {
        val tracks = ids.mapNotNull(index::track)
        val missing = ids.filter(index::isMissing)
        return MediaCollection(
            id = id, type = CollectionType.Playlist, title = title, description = "", owner = "You",
            color = paletteColor(id), trackIds = tracks.map { it.id }, artworkUri = tracks.firstOrNull()?.artworkUri,
            missing = missing.size, missingVideos = missing.count { isVideoId(it) },
        )
    }
}
