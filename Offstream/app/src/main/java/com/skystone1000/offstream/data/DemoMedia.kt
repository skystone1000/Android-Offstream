package com.skystone1000.offstream.data

import com.skystone1000.offstream.R
import com.skystone1000.offstream.media.AudioRow
import com.skystone1000.offstream.media.VideoRow

/**
 * The one song and one video that come with the app (made by tools/make-demo-media.sh), as MediaStore-style rows,
 * so the rest of the app treats them like any other file. They sit in a folder of their own, "Demo".
 */
object DemoMedia {
    private const val ROW_ID = -1L
    private const val FOLDER = "Demo/"

    fun audio(packageName: String) = AudioRow(
        id = ROW_ID, title = "Demo song", displayName = "demo_song.mp3",
        artist = "Offstream", artistId = ROW_ID, album = "Offstream demo", albumId = ROW_ID,
        durationMs = 40_180, rawTrack = 1, year = null, dateAddedSec = 0, sizeBytes = 644_000,
        mimeType = "audio/mpeg", folder = FOLDER, uri = "android.resource://$packageName/${R.raw.demo_song}",
    )

    fun video(packageName: String) = VideoRow(
        id = ROW_ID, title = "Demo video", displayName = "demo_video.mp4",
        durationMs = 20_000, width = 1280, height = 720, sizeBytes = 1_200_000, dateAddedSec = 0,
        mimeType = "video/mp4", folder = FOLDER, uri = "android.resource://$packageName/${R.raw.demo_video}",
    )

    fun isDemo(id: String): Boolean = id == "t$ROW_ID" || id == "v$ROW_ID"
}
