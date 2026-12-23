package com.skystone1000.offstream.ui.components

import com.skystone1000.offstream.data.MusicRepository
import com.skystone1000.offstream.data.model.CollectionType
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.data.model.counted

/** The line under a collection's title in lists: what it is, and whose or how much. */
fun MusicRepository.subtitleOf(c: MediaCollection): String = when (c.type) {
    CollectionType.Album -> "Album · ${c.owner}"
    CollectionType.Playlist -> "Playlist · ${contentsOf(c)}"
    CollectionType.Folder, CollectionType.Genre -> "${c.type.label} · ${c.trackIds.size.counted("song")}"
}

/** "9 songs", "2 videos" or "9 songs, 2 videos". */
fun MusicRepository.contentsOf(c: MediaCollection): String = tracksOf(c).contents()

fun List<Track>.contents(): String {
    val videos = count { it.isVideo }
    val songs = size - videos
    return listOfNotNull(
        songs.counted("song").takeIf { songs > 0 || videos == 0 },
        videos.counted("video").takeIf { videos > 0 },
    ).joinToString()
}

/** The folder's path, when its name alone doesn't say it, and how many songs are in it. */
fun MediaCollection.folderSubtitle(): String =
    listOfNotNull(description.takeIf { it.isNotEmpty() && it != title }, trackIds.size.counted("song")).joinToString(" · ")
