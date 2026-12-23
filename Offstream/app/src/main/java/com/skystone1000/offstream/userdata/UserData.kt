package com.skystone1000.offstream.userdata

import com.skystone1000.offstream.player.RepeatMode
import kotlinx.serialization.Serializable

/**
 * Everything the user has done in the app, stored as one JSON file. Ids of media that isn't on the device right
 * now stay here: a removed SD card or a revoked permission must not cost the user their likes and playlists.
 */
@Serializable
data class UserData(
    /** Newest first. May hold video ids. */
    val likedTrackIds: List<String> = emptyList(),
    val playlists: List<StoredPlaylist> = emptyList(),
    val playCounts: Map<String, Int> = emptyMap(),
    /** Albums, playlists, folders and artists that were played, newest first. */
    val recentCollectionIds: List<String> = emptyList(),
    /** Saved albums and playlists and followed artists, newest first. */
    val savedIds: List<String> = emptyList(),
    val videoPositions: Map<String, Long> = emptyMap(),
    /** The subtitle files the user added to a video, by the video's id. Newest first. */
    val subtitles: Map<String, List<StoredSubtitle>> = emptyMap(),
    /** Which file every song and video above is, and which album or artist, as far as known. See [matched]. */
    val files: Map<String, StoredFile> = emptyMap(),
    val groups: Map<String, StoredGroup> = emptyMap(),
    /** MediaStore's version that the ids are from. Empty in files from before Offstream kept it. */
    val mediaVersion: String = "",
)

/** A subtitle file outside the library, which Offstream may read for as long as it keeps the permission. */
@Serializable
data class StoredSubtitle(val uri: String, val name: String)

/** [trackIds] may hold video ids, and never holds an id twice. */
@Serializable
data class StoredPlaylist(val id: String, val name: String, val trackIds: List<String>, val createdAtMs: Long)

@Serializable
data class StoredItem(val id: String, val uri: String, val title: String, val artist: String, val isVideo: Boolean)

/** The last queue. [shuffleOrder]: indices into [items] in play order, or empty while not shuffled. */
@Serializable
data class StoredQueue(
    val items: List<StoredItem> = emptyList(),
    val contextLabel: String = "",
    val contextTitle: String = "",
    val contextId: String? = null,
    val shuffleOrder: List<Int> = emptyList(),
    /** MediaStore's version that the ids are from. Empty when it isn't known. */
    val mediaVersion: String = "",
)

/** Where in the last queue the player was. */
@Serializable
data class StoredPlace(
    val itemId: String = "",
    val index: Int = 0,
    val positionMs: Long = 0,
    val shuffle: Boolean = false,
    val repeat: RepeatMode = RepeatMode.Off,
)

/** [StoredQueue] and [StoredPlace] together: everything it takes to bring the last queue back. */
data class StoredSession(
    val items: List<StoredItem>,
    val index: Int,
    val positionMs: Long,
    val contextLabel: String,
    val contextTitle: String,
    val contextId: String?,
    val shuffle: Boolean,
    val repeat: RepeatMode,
    val shuffleOrder: List<Int> = emptyList(),
    /** MediaStore's version that the ids are from. Empty when it isn't known. */
    val mediaVersion: String = "",
)
