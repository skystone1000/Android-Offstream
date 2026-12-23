package com.skystone1000.offstream.media

import com.skystone1000.offstream.data.SearchResults
import com.skystone1000.offstream.data.model.Artist
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.asTrack
import com.skystone1000.offstream.data.model.folderName
import com.skystone1000.offstream.data.model.paletteColor
import com.skystone1000.offstream.userdata.PhoneFiles

const val UNKNOWN_ARTIST = "Unknown artist"
const val UNKNOWN_ALBUM = "Unknown album"

/**
 * Everything found on the device, cleaned up and grouped: an immutable snapshot of one scan. Pure Kotlin, built
 * off the main thread by [LocalMediaLibrary].
 */
class MediaIndex private constructor(
    val tracks: List<Track>,
    val albums: List<MediaCollection>,
    val artists: List<Artist>,
    val folders: List<MediaCollection>,
    val genres: List<MediaCollection>,
    val videos: List<Video>,
    hidden: List<Track> = emptyList(),
    /** Which files the ids of this scan stand for. Null while Offstream may not read any. */
    val phone: PhoneFiles? = null,
) {
    private val tracksById = tracks.associateBy { it.id }
    private val hiddenByAlbum = hidden.groupBy { it.collectionId }
    private val videosById = videos.associateBy { it.id }
    private val artistsById = artists.associateBy { it.id }
    private val collectionsById = (albums + folders + genres).associateBy { it.id }
    private val tracksByArtist = HashMap<String, MutableList<Track>>().also { map ->
        tracks.forEach { t -> t.artistIds.forEach { map.getOrPut(it) { mutableListOf() } += t } }
    }
    private val albumsByArtist: Map<String?, List<MediaCollection>> = albums.groupBy { it.artistId }

    /** A song, or a video as a track, so queues and playlists treat both the same way. */
    fun track(id: String): Track? = tracksById[id] ?: videosById[id]?.asTrack()
    fun video(id: String): Video? = videosById[id]
    fun artist(id: String): Artist? = artistsById[id]

    /** An album, a folder or a genre. */
    fun collection(id: String): MediaCollection? = collectionsById[id]
    fun tracksOf(c: MediaCollection): List<Track> = c.trackIds.mapNotNull(::track)
    fun tracksByArtist(artistId: String): List<Track> = tracksByArtist[artistId].orEmpty()
    fun albumsByArtist(artistId: String): List<MediaCollection> = albumsByArtist[artistId].orEmpty()

    fun search(query: String): SearchResults {
        val q = query.trim()
        if (q.isEmpty()) return SearchResults(q)
        fun String.hit() = contains(q, ignoreCase = true)
        return SearchResults(
            query = q,
            artists = artists.filter { it.name.hit() },
            tracks = tracks.filter { it.title.hit() || it.artistNames.hit() || it.albumTitle.hit() || it.folder.hit() },
            albums = albums.filter { it.title.hit() || it.owner.hit() },
            videos = videos.filter { it.title.hit() || it.folder.hit() },
        )
    }

    /** Songs of an album that the settings hide, because they are short or in a hidden folder. They aren't in anything else here. */
    fun hiddenIn(albumId: String): List<Track> = hiddenByAlbum[albumId].orEmpty()

    /** Whether [id] isn't on the phone. What the settings hide is, and so may be what Offstream has no access to. */
    fun isMissing(id: String): Boolean = phone?.isMissing(id) == true

    companion object {
        val Empty = MediaIndex(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

        fun build(
            audio: List<AudioRow>,
            video: List<VideoRow>,
            audioBaseUri: String,
            videoBaseUri: String,
            minTrackDurationMs: Long = 30_000,
            excludedFolders: Set<String> = emptySet(),
            sidecars: Sidecars = Sidecars(emptyList()),
            phone: PhoneFiles? = null,
        ): MediaIndex {
            fun isShown(row: AudioRow): Boolean {
                val longEnough = row.durationMs == 0L || row.durationMs >= minTrackDurationMs || row.uri != null
                return longEnough && !isExcluded(row.folder, excludedFolders)
            }
            val albumOrder = HashMap<String, Int>(audio.size)
            val genreNames = HashMap<String, List<String>>()
            fun trackOf(row: AudioRow): Track {
                val albumId = "al${row.albumId}"
                val uri = row.uri ?: "$audioBaseUri/${row.id}"
                return Track(
                    id = "t${row.id}",
                    title = titleOf(row.title, row.displayName),
                    artistIds = listOf("ar${row.artistId}"),
                    artistNames = known(row.artist) ?: UNKNOWN_ARTIST,
                    collectionId = albumId,
                    color = paletteColor(albumId),
                    durationMs = row.durationMs,
                    uri = uri,
                    albumTitle = known(row.album) ?: UNKNOWN_ALBUM,
                    trackNumber = trackNumberOf(row.rawTrack),
                    year = row.year?.takeIf { it > 0 },
                    dateAddedSec = row.dateAddedSec,
                    folder = row.folder,
                    artworkUri = artworkUriOf(uri, row.modifiedSec),
                    mimeType = row.mimeType,
                    lyricsUri = sidecars.lyricsUri(row.folder, row.displayName),
                    genre = known(row.genre),
                    discNumber = discNumberOf(row.rawTrack),
                ).also {
                    albumOrder[it.id] = albumPosition(row.rawTrack)
                    genreNames[it.id] = genresOf(row.genre)
                }
            }
            val (shown, hidden) = audio.partition(::isShown)
            val tracks = shown.map(::trackOf).sortedWith(byTitle)

            val albums = tracks.groupBy { it.collectionId }.map { (id, songs) ->
                val ordered = songs.sortedBy { albumOrder.getValue(it.id) } // stable, so ties stay in title order
                val owner = ordered.groupingBy { it.artistIds.first() to it.artistNames }.eachCount().maxBy { it.value }.key
                MediaCollection(
                    id = id,
                    type = CollectionType.Album,
                    title = ordered.first().albumTitle,
                    description = "",
                    owner = owner.second,
                    color = paletteColor(id),
                    trackIds = ordered.map { it.id },
                    year = ordered.firstNotNullOfOrNull { it.year },
                    artistId = owner.first,
                    artworkUri = ordered.first().artworkUri,
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

            val artists = tracks.groupBy { it.artistIds.first() }.map { (id, songs) ->
                Artist(id, songs.first().artistNames, paletteColor(id), songs.size, songs.first().artworkUri)
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

            val folders = tracks.groupBy { it.folder }.map { (path, songs) ->
                MediaCollection(
                    id = "f:$path",
                    type = CollectionType.Folder,
                    title = folderName(path),
                    description = path.trimEnd('/'),
                    owner = "",
                    color = paletteColor("f:$path"),
                    trackIds = songs.map { it.id },
                    artworkUri = songs.first().artworkUri,
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

            // One genre per name, whatever its letter case, shown the way most songs spell it.
            val genres = tracks.flatMap { t -> genreNames.getValue(t.id).map { it to t } }.groupBy { it.first.lowercase() }.map { (key, songs) ->
                val id = "g:$key"
                MediaCollection(
                    id = id,
                    type = CollectionType.Genre,
                    title = songs.groupingBy { it.first }.eachCount().maxBy { it.value }.key,
                    description = "",
                    owner = "",
                    color = paletteColor(id),
                    trackIds = songs.map { it.second.id },
                    artworkUri = songs.first().second.artworkUri,
                )
            }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })

            val videos = video.filterNot { isExcluded(it.folder, excludedFolders) }.map { row ->
                Video(
                    id = "v${row.id}",
                    title = titleOf(row.title, row.displayName),
                    uri = row.uri ?: "$videoBaseUri/${row.id}",
                    durationMs = row.durationMs,
                    width = row.width,
                    height = row.height,
                    sizeBytes = row.sizeBytes,
                    folder = row.folder,
                    dateAddedSec = row.dateAddedSec,
                    color = paletteColor("v${row.id}"),
                    mimeType = row.mimeType,
                    subtitles = sidecars.subtitles(row.folder, row.displayName),
                )
            }.sortedByDescending { it.dateAddedSec }

            return MediaIndex(tracks, albums, artists, folders, genres, videos, hidden.map(::trackOf).sortedWith(byTitle), phone)
        }

        private val byTitle = compareBy(String.CASE_INSENSITIVE_ORDER, Track::title)

        /** Sorts by disc, then track. Files without a disc count as disc 1, files without a track go last. */
        private fun albumPosition(raw: Int?): Int {
            val track = trackNumberOf(raw) ?: return Int.MAX_VALUE
            return discNumberOf(raw) * 1000 + track
        }
    }
}

/** Hiding a folder hides the folders inside it too. The storage root ("") stands only for itself. */
fun isExcluded(folder: String, excludedFolders: Set<String>): Boolean =
    excludedFolders.any { it == folder || (it.isNotEmpty() && folder.startsWith(it)) }
