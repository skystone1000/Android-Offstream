package com.example.musify.userdata

import com.example.musify.player.RepeatMode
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
    val lastSession: StoredSession? = null,
)

/** [trackIds] may hold video ids, and never holds an id twice. */
@Serializable
data class StoredPlaylist(val id: String, val name: String, val trackIds: List<String>, val createdAtMs: Long)

@Serializable
data class StoredItem(val id: String, val uri: String, val title: String, val artist: String, val isVideo: Boolean)

/** The queue as it was when playback last changed, so it can be brought back after the app was closed. */
@Serializable
data class StoredSession(
    val items: List<StoredItem>,
    val index: Int,
    val positionMs: Long,
    val contextLabel: String,
    val contextTitle: String,
    val contextId: String?,
    val shuffle: Boolean,
    val repeat: RepeatMode,
)
