package com.skystone1000.offstream.playback

import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.counted

/** One row of a list outside the app, in a car for example. What can't be opened can be played. */
data class BrowseNode(val id: String, val title: String, val subtitle: String = "", val artworkUri: String? = null, val browsable: Boolean)

/** What a tap on a row plays: the whole list, from the tapped song. */
data class PlayRequest(val tracks: List<Track>, val index: Int, val context: PlayContext)

/**
 * The library as lists for a car: four tabs, then albums, playlists and artists, then songs. No videos. A list keeps
 * the id it has in the app. A song's id is `<list id>/<track id>`, so a tap knows which list to play. It is split
 * at the last slash, because the ids of folders contain slashes too.
 */
class BrowseTree(private val repository: MusicRepository) {
    private val tabs = listOf(HOME to "Home", PLAYLISTS to "Playlists", ALBUMS to "Albums", ARTISTS to "Artists")
        .map { (id, title) -> BrowseNode(id, title, browsable = true) }

    fun node(id: String): BrowseNode? = when (id) {
        ROOT -> BrowseNode(ROOT, "Offstream", browsable = true)
        ALL -> allSongs()
        else -> tabs.firstOrNull { it.id == id }
            ?: repository.collection(id)?.toNode()
            ?: repository.artist(id)?.toNode()
            ?: song(id)?.let { it.tracks[it.index].toNode(id.substringBeforeLast('/')) }
    }

    /** The rows of the list [id]. Null when there is no such list. */
    fun children(id: String): List<BrowseNode>? = when (id) {
        ROOT -> tabs
        HOME -> if (repository.allTracks.isEmpty()) emptyList() else listOf(allSongs()) + repository.quickPicks.withSongs()
        PLAYLISTS -> repository.playlists.withSongs()
        ALBUMS -> repository.albums.map { it.toNode() }
        ARTISTS -> repository.artists.map { it.toNode() }
        else -> songsOf(id)?.let { list -> list.tracks.map { it.toNode(id) } }
    }

    /** What the row [id] plays: a song in its list, or a whole list. Null when it's gone. */
    fun request(id: String): PlayRequest? = song(id) ?: songsOf(id)?.let { list ->
        list.tracks.firstOrNull()?.let { PlayRequest(list.tracks, 0, list.context(it)) }
    }

    private fun song(id: String): PlayRequest? {
        val list = songsOf(id.substringBeforeLast('/', missingDelimiterValue = "")) ?: return null
        val index = list.tracks.indexOfFirst { it.id == id.substringAfterLast('/') }
        return if (index < 0) null else PlayRequest(list.tracks, index, list.context(list.tracks[index]))
    }

    fun search(query: String): List<BrowseNode> {
        val results = repository.search(query)
        return results.artists.map { it.toNode() } + results.playlists.withSongs() + results.albums.map { it.toNode() } +
            results.tracks.map { it.toNode(SEARCH + query) }
    }

    /** What to play when somebody asks for [query] by voice. An exact name wins; nothing at all means "play music". */
    fun requestFor(query: String): PlayRequest? {
        val name = query.trim()
        if (name.isEmpty()) return request(ALL)
        val results = repository.search(name)
        val lists = results.artists.map { it.id to it.name } + (results.playlists + results.albums).map { it.id to it.title }
        val exact = lists.filter { it.second.equals(name, ignoreCase = true) }
        return exact.firstNotNullOfOrNull { request(it.first) }
            ?: request(SEARCH + name)
            ?: lists.firstNotNullOfOrNull { request(it.first) }
    }

    private class SongList(val tracks: List<Track>, val context: (Track) -> PlayContext)

    /** The songs of an album, playlist, folder, genre or artist, of everything, or of a search. */
    private fun songsOf(id: String): SongList? {
        if (id == ALL) return SongList(repository.allTracks) { PlayContext("Playing from your phone", "Songs") }
        if (id.startsWith(SEARCH)) return SongList(repository.search(id.removePrefix(SEARCH)).tracks) { PlayContext("Playing from search", "“${it.title}”") }
        repository.collection(id)?.let { collection ->
            return SongList(collection.songs()) { PlayContext("Playing from ${collection.type.label.lowercase()}", collection.title, id) }
        }
        return repository.artist(id)?.let { artist ->
            SongList(repository.tracksByArtist(id)) { PlayContext("Playing from artist", artist.name, id) }
        }
    }

    private fun MediaCollection.songs() = repository.tracksOf(this).filter { !it.isVideo }
    private fun List<MediaCollection>.withSongs() = filter { it.songs().isNotEmpty() }.map { it.toNode() }

    private fun allSongs() = BrowseNode(ALL, "All songs", repository.allTracks.size.counted("song"), browsable = true)

    private fun MediaCollection.toNode() = BrowseNode(
        id, title, if (type == CollectionType.Album) owner else songs().size.counted("song"), artworkUri, browsable = true,
    )

    private fun Artist.toNode() = BrowseNode(id, name, trackCount.counted("song"), artworkUri, browsable = true)
    private fun Track.toNode(listId: String) = BrowseNode("$listId/$id", title, artistNames, artworkUri, browsable = false)

    companion object {
        const val ROOT = "root"
        const val HOME = "home"
        const val PLAYLISTS = "playlists"
        const val ALBUMS = "albums"
        const val ARTISTS = "artists"
        const val ALL = "all"
        private const val SEARCH = "search:"

        /** The lists that change when the library does. */
        val TABS = listOf(HOME, PLAYLISTS, ALBUMS, ARTISTS)
    }
}
