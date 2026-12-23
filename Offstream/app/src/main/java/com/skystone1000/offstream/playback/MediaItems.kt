package com.skystone1000.offstream.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.paletteColor
import com.skystone1000.offstream.media.ArtworkProvider
import com.skystone1000.offstream.media.artworkPath
import com.skystone1000.offstream.player.PlayerState
import com.skystone1000.offstream.player.QueuedTrack
import com.skystone1000.offstream.player.RepeatMode
import com.skystone1000.offstream.userdata.StoredItem
import com.skystone1000.offstream.userdata.StoredSession

fun Track.toStoredItem() = StoredItem(id, uri, title, artistNames, isVideo)

fun Track.toMediaItem(): MediaItem = toStoredItem().toMediaItem(albumTitle, collectionId, trackNumber, discNumber, artworkUri ?: uri).buildUpon()
    .setSubtitleConfigurations(
        subtitles.mapIndexed { i, file ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(file.uri)).setId(file.uri).setMimeType(file.mimeType).setLanguage(file.language).setLabel(file.label)
                // Shows by itself, because the user asked for it. Files that were only found wait to be chosen.
                .setSelectionFlags(if (i == 0 && file.picked) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        },
    )
    .build()

private const val ALBUM_ID = "albumId"

/**
 * [ArtworkBitmapLoader] reads the cover or a frame from the file, so its artwork uri is the item's own, if need be with the time of the last change.
 * The album, the disc and the track number tell [CrossfadeSink] which songs belong together.
 */
fun StoredItem.toMediaItem(albumTitle: String = "", albumId: String = "", trackNumber: Int? = null, discNumber: Int = 1, artworkUri: String = uri): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(albumTitle.ifEmpty { null })
            .setTrackNumber(trackNumber)
            .setDiscNumber(discNumber)
            .setExtras(Bundle().apply { putString(ALBUM_ID, albumId) })
            .setArtworkUri(Uri.parse(artworkUri))
            .setMediaType(if (isVideo) MediaMetadata.MEDIA_TYPE_VIDEO else MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build(),
    )
    .build()

/** The same item for others to show, with a cover they can read. Not for playing. */
fun MediaItem.forDisplay(packageName: String): MediaItem = buildUpon()
    .setMediaMetadata(mediaMetadata.buildUpon().setArtworkUri(sharedArtwork((mediaMetadata.artworkUri ?: localConfiguration?.uri).toString(), packageName)).build())
    .build()

private fun sharedArtwork(uri: String, packageName: String): Uri? =
    artworkPath(uri, packageName)?.let { Uri.parse("content://${ArtworkProvider.authority(packageName)}/$it") }

/**
 * A row of [BrowseTree] for a car. A song has no uri here: the service finds it again by its id. The cover comes from
 * [ArtworkProvider], because only Offstream can read it from the song itself.
 */
fun BrowseNode.toMediaItem(packageName: String): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setArtist(subtitle)
            .setArtworkUri(artworkUri?.let { sharedArtwork(it, packageName) })
            .setMediaType(if (browsable) MediaMetadata.MEDIA_TYPE_FOLDER_MIXED else MediaMetadata.MEDIA_TYPE_MUSIC)
            .setIsBrowsable(browsable)
            .setIsPlayable(!browsable)
            .build(),
    )
    .build()

/** A stored queue as player items: the library's version of each, which knows its subtitle files, or what was stored. */
fun List<StoredItem>.toMediaItems(resolve: (String) -> Track?): List<MediaItem> = map { resolve(it.id)?.toMediaItem() ?: it.toMediaItem() }

fun MediaItem.toStoredItem() = StoredItem(
    id = mediaId,
    // The player's own uri doesn't reach the UI, but the one of the artwork does.
    uri = (localConfiguration?.uri ?: mediaMetadata.artworkUri?.buildUpon()?.fragment(null)?.build())?.toString().orEmpty(),
    title = mediaMetadata.title?.toString().orEmpty(),
    artist = mediaMetadata.artist?.toString().orEmpty(),
    isVideo = mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO,
)

/** What decides whether this item fades. [durationMs] is what the player found in the file. */
fun MediaItem.toFadeItem(durationMs: Long) = FadeItem(
    id = mediaId,
    isVideo = mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO,
    albumId = mediaMetadata.extras?.getString(ALBUM_ID).orEmpty(),
    trackNumber = mediaMetadata.trackNumber,
    durationMs = durationMs.coerceAtLeast(0),
    discNumber = mediaMetadata.discNumber ?: 1,
)

/** Where the queue came from. It travels as the player's playlist metadata, so the service and a new activity see it. */
data class PlayContext(val label: String = "", val title: String = "", val id: String? = null)

private const val CONTEXT_ID = "contextId"

fun PlayContext.toMetadata(): MediaMetadata = MediaMetadata.Builder()
    .setTitle(title)
    .setSubtitle(label)
    .setExtras(Bundle().apply { putString(CONTEXT_ID, id) })
    .build()

fun MediaMetadata.toPlayContext() = PlayContext(subtitle?.toString().orEmpty(), title?.toString().orEmpty(), extras?.getString(CONTEXT_ID))

val StoredSession.context get() = PlayContext(contextLabel, contextTitle, contextId)

/** What the player says about itself, without Media3 types, so [toState] can be tested on its own. */
data class PlayerSnapshot(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    /** What plays after the current item, in play order. */
    val upNextIndices: List<Int> = emptyList(),
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
    val speed: Float = 1f,
)

/** The queue as tracks. [resolve] finds them in the library; the rest falls back to what the item itself says. */
fun resolveQueue(items: List<StoredItem>, resolve: (String) -> Track?): List<Track> = items.map { resolve(it.id) ?: it.toTrack() }

fun PlayerSnapshot.toState(previous: PlayerState): PlayerState {
    val current = queue.getOrNull(currentIndex)
    return previous.copy(
        queue = queue,
        index = if (current == null) -1 else currentIndex,
        upNext = upNextIndices.mapNotNull { i -> queue.getOrNull(i)?.let { QueuedTrack(i, it) } },
        isPlaying = isPlaying,
        durationMs = if (durationMs > 0) durationMs else current?.durationMs ?: 0,
        shuffle = shuffle,
        repeat = repeat,
        speed = speed,
    )
}

/** A queue item that isn't in the library: hidden since, deleted, or opened from another app. */
private fun StoredItem.toTrack() = Track(
    id = id, title = title, artistIds = emptyList(), artistNames = artist, collectionId = "",
    color = paletteColor(id), durationMs = 0, uri = uri, isVideo = isVideo, artworkUri = uri.ifEmpty { null },
)

/**
 * A track's id without the number the player puts in front of it. It only does that for a video with subtitle files, so
 * without this a track isn't the same one after the first file was added.
 */
fun trackKey(formatId: String?): String? = formatId?.replace(TRACK_NUMBER, "")

private val TRACK_NUMBER = Regex("^\\d+:")
