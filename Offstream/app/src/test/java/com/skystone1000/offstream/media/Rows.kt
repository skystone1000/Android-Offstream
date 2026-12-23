package com.skystone1000.offstream.media

const val AUDIO_BASE = "content://media/external/audio/media"
const val VIDEO_BASE = "content://media/external/video/media"

/** An [AudioRow] with sensible defaults, for tests. */
fun row(
    id: Long = 1,
    title: String? = "Title $id",
    displayName: String = "file$id.mp3",
    artist: String? = "Artist",
    artistId: Long = 1,
    album: String? = "Album",
    albumId: Long = 1,
    durationMs: Long = 200_000,
    rawTrack: Int? = null,
    year: Int? = null,
    dateAddedSec: Long = 1_000,
    folder: String = "Music/",
    uri: String? = null,
    genre: String? = null,
    modifiedSec: Long = 0,
) = AudioRow(id, title, displayName, artist, artistId, album, albumId, durationMs, rawTrack, year, dateAddedSec, 1_000_000, "audio/mpeg", folder, uri, genre, modifiedSec)

/** A [VideoRow] with sensible defaults, for tests. */
fun videoRow(
    id: Long = 1,
    title: String? = "Video $id",
    durationMs: Long = 60_000,
    dateAddedSec: Long = 1_000,
    folder: String = "Movies/",
    uri: String? = null,
    displayName: String = "video$id.mp4",
) = VideoRow(id, title, displayName, durationMs, 1280, 720, 5_000_000, dateAddedSec, "video/mp4", folder, uri)

fun index(
    vararg audio: AudioRow,
    videos: List<VideoRow> = emptyList(),
    excluded: Set<String> = emptySet(),
    minTrackDurationMs: Long = 30_000,
    sidecars: Sidecars = Sidecars(emptyList()),
) = MediaIndex.build(audio.toList(), videos, AUDIO_BASE, VIDEO_BASE, minTrackDurationMs, excluded, sidecars)
