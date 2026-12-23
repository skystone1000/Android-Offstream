package com.skystone1000.offstream.data

import com.skystone1000.offstream.data.model.LyricLine
import com.skystone1000.offstream.media.AudioRow
import com.skystone1000.offstream.media.MediaIndex
import com.skystone1000.offstream.media.VideoRow
import com.skystone1000.offstream.userdata.StoredPlaylist
import com.skystone1000.offstream.userdata.UserData

/** Numbered copies of the demo song and video, for `@Preview`s only. */
object PreviewData {
    private val song: AudioRow = DemoMedia.audio("preview")
    private val video: VideoRow = DemoMedia.video("preview")

    val index: MediaIndex = MediaIndex.build(
        audio = (1..12L).map { n ->
            val album = (n - 1) / 4 + 1
            val artist = if (album == 3L) 2L else 1L
            song.copy(
                id = n, title = "Demo song $n", artist = "Demo artist $artist", artistId = artist,
                album = "Demo album $album", albumId = album, rawTrack = ((n - 1) % 4 + 1).toInt(),
                durationMs = song.durationMs * n, dateAddedSec = n,
            )
        },
        video = (1..4L).map { n -> video.copy(id = n, title = "Demo video $n", durationMs = video.durationMs * n * 7, dateAddedSec = n) },
        audioBaseUri = "", videoBaseUri = "",
    )

    val repository: MusicRepository = LocalMusicRepository(
        index,
        UserData(
            likedTrackIds = listOf("t1", "t5", "t9"),
            playlists = listOf(StoredPlaylist("p1", "Demo playlist", listOf("t2", "v1", "t7"), 1)),
            playCounts = mapOf("t2" to 12, "t3" to 4),
            recentCollectionIds = listOf("p1", "al2"),
            savedIds = listOf("al1"),
        ),
    )

    val lyrics = Lyrics(synced = true, lines = listOf(
        LyricLine(2_000, "Hum along, this line is a demo"),
        LyricLine(8_000, "The next one is a demo too"),
        LyricLine(14_000, "Nothing here was ever sung"),
        LyricLine(20_000, "It only shows you what it could do"),
    ))
}
