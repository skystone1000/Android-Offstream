package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.media.isExternalId

internal const val MAX_RECENTS = 20
private const val WATCHED_ENOUGH_MS = 5_000L
private const val MAX_SUBTITLES = 5

private fun List<String>.toggled(id: String) = if (id in this) this - id else listOf(id) + this

/** Newest first. */
fun UserData.toggleLike(trackId: String) = if (isExternalId(trackId)) this else copy(likedTrackIds = likedTrackIds.toggled(trackId))

/** The heart on albums and playlists, and Follow on artists. */
fun UserData.toggleSaved(id: String) = copy(savedIds = savedIds.toggled(id))

fun UserData.recordPlay(trackId: String) = if (isExternalId(trackId)) this else copy(playCounts = playCounts + (trackId to (playCounts[trackId] ?: 0) + 1))

fun UserData.recordCollection(id: String) = copy(recentCollectionIds = (listOf(id) + (recentCollectionIds - id)).take(MAX_RECENTS))

/** Remembers where to resume. Barely started or almost finished videos start over. */
fun UserData.saveVideoPosition(videoId: String, positionMs: Long, durationMs: Long): UserData {
    if (isExternalId(videoId)) return this
    val worthKeeping = positionMs >= WATCHED_ENOUGH_MS && (durationMs <= 0 || positionMs <= durationMs * 0.95)
    return copy(videoPositions = if (worthKeeping) videoPositions + (videoId to positionMs) else videoPositions - videoId)
}

/** Where [id] starts playing: where a video was left, unless resuming is turned off. */
fun UserData.startPosition(id: String, resumeVideos: Boolean): Long = if (resumeVideos) videoPositions[id] ?: 0 else 0

/** Only for a file the user deleted. A file that merely isn't found keeps its place, because it may come back. */
fun UserData.forget(id: String) = copy(
    likedTrackIds = likedTrackIds - id,
    playlists = playlists.map { if (id in it.trackIds) it.copy(trackIds = it.trackIds - id) else it },
    playCounts = playCounts - id,
    videoPositions = videoPositions - id,
    subtitles = subtitles - id,
)

/** An album or artist has a new id. If that one was there already, both become one. */
fun UserData.moved(from: String, to: String): UserData {
    fun List<String>.moved() = map { if (it == from) to else it }.distinct()
    return copy(savedIds = savedIds.moved(), recentCollectionIds = recentCollectionIds.moved())
}

/** Newest first, and only the last few of each video. */
fun UserData.addSubtitle(videoId: String, subtitle: StoredSubtitle): UserData {
    if (isExternalId(videoId)) return this
    val others = subtitles[videoId].orEmpty().filterNot { it.uri == subtitle.uri }
    return copy(subtitles = subtitles + (videoId to (listOf(subtitle) + others).take(MAX_SUBTITLES)))
}

fun UserData.removeSubtitle(videoId: String, uri: String): UserData {
    val left = subtitles[videoId]?.filterNot { it.uri == uri } ?: return this
    return copy(subtitles = if (left.isEmpty()) subtitles - videoId else subtitles + (videoId to left))
}

/** Adds a playlist to the front and returns its id. A blank name becomes "My playlist #N". */
fun UserData.createPlaylist(name: String, nowMs: Long): Pair<UserData, String> {
    val taken = playlists.mapTo(HashSet()) { it.id }
    val id = generateSequence(nowMs) { it + 1 }.map { "p$it" }.first { it !in taken }
    val playlist = StoredPlaylist(id, name.trim().ifEmpty { "My playlist #${playlists.size + 1}" }, emptyList(), nowMs)
    return copy(playlists = listOf(playlist) + playlists) to id
}

/** A blank name keeps the old one. */
fun UserData.renamePlaylist(id: String, name: String) = editPlaylist(id) { it.copy(name = name.trim().ifEmpty { it.name }) }

fun UserData.deletePlaylist(id: String) = copy(
    playlists = playlists.filterNot { it.id == id },
    recentCollectionIds = recentCollectionIds - id,
    savedIds = savedIds - id,
)

/** Adds what isn't in the playlist yet, and returns how many that were. */
fun UserData.addToPlaylist(id: String, trackIds: List<String>): Pair<UserData, Int> {
    val playlist = playlists.firstOrNull { it.id == id } ?: return this to 0
    val new = trackIds.distinct().filterNot { it in playlist.trackIds || isExternalId(it) }
    return editPlaylist(id) { it.copy(trackIds = it.trackIds + new) } to new.size
}

fun UserData.removeFromPlaylist(id: String, trackId: String) = editPlaylist(id) { it.copy(trackIds = it.trackIds - trackId) }

/**
 * Moves [trackId] to where [targetId] is now. By id, not by position: the screen leaves out items that aren't on
 * the phone at the moment, so its positions differ from the stored ones.
 */
fun UserData.movePlaylistItem(id: String, trackId: String, targetId: String) = editPlaylist(id) { playlist ->
    val from = playlist.trackIds.indexOf(trackId)
    val to = playlist.trackIds.indexOf(targetId)
    if (from < 0 || to < 0) playlist
    else playlist.copy(trackIds = playlist.trackIds.toMutableList().apply { add(to, removeAt(from)) })
}

private fun UserData.editPlaylist(id: String, edit: (StoredPlaylist) -> StoredPlaylist) =
    copy(playlists = playlists.map { if (it.id == id) edit(it) else it })
