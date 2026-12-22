---
title: Richer local library - lyrics, subtitles, genres, cover colors and volume leveling
status: completed
last_updated: 2026-12-22
scope: The next set of backlog features, all of them working without internet. Reads more from the files already on the phone (genres, lyrics, separate subtitle files, ReplayGain, cover colors), lets videos be liked, brings back the screen you left, and recognises library files opened from another app. Covers B-06, B-13 to B-17, B-22, B-25 and B-58. Everything else stays in docs/BACKLOG.md.
---

# Richer Local Library Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Musify uses what is already in and next to the user's files: genres, lyrics, subtitles, loudness
tags and cover colors.

**Architecture:** `MediaStoreScanner` also reads genres and the `.lrc`/subtitle files that sit beside songs and
videos, and `MediaIndex` attaches them. Lyrics are read only for the song that is playing, by a new
`LyricsLoader`. Volume leveling happens in `PlaybackService`, from tags the player has already parsed.
Rules are plain functions with JVM tests, as in plan_2.

**Tech Stack:** what the app has now, plus `androidx.media3:media3-inspector:1.11.1` (reads a file's tags) and
`androidx.palette:palette:1.1.0` (colors from a cover). No new permission.

**Spec:** the [Spec](#spec) section below, and the listed rows of [BACKLOG.md](../BACKLOG.md).

## Spec

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | What goes in this set | B-06, B-13, B-14, B-15, B-16, B-17, B-22, B-25, B-58. The [last section](#left-for-later) says why the rest waits. |
| D2 | Where lyrics come from | A `.lrc` file with the song's name in the same folder, else the lyrics inside the song's tags. Musify never looks online and has no lyrics editor. |
| D3 | How lyrics are shared | As text through Android's share sheet: 1 to 5 neighbouring lines, then the title and artist. No picture card. |
| D4 | Where liked videos go | In the same list as liked songs, which is renamed from "Liked Songs" to **"Liked"**. |
| D5 | Volume leveling | Off by default. It uses the files' ReplayGain tags and only ever makes loud songs quieter, so nothing distorts. **Songs without these tags play as they do now.** |
| D6 | Which subtitles start by themselves | None. A separate subtitle file shows up in "Audio and subtitles", where the user picks it. |
| D7 | What comes back after Android closes the app | The tab and its open pages. Full-screen players close to the mini player. Swiping the app away still starts at Home, as Android intends. |

### What was tested before writing this

Checked on 2026-12-22 on the Android 16 emulator, with a throwaway app that had Musify's permissions:

- `.lrc` and `.srt` files are listed in `MediaStore.Files` and can be opened through their content uri, even with
  only the music permission. **Other Android versions are untested** (B-54, B-55).
- `MediaStore.Audio.Media.GENRE` returns `Rock; Pop` for a file with two genres, and `Rock` for the old ID3 code `(17)`.
- `MetadataRetriever` (media3-inspector) reads a file's tags in about 30 to 700 ms, so never for a whole library.
- Lyrics arrive in different shapes: MP3 `USLT` as an undecoded `BinaryFrame`, or as `TXXX` described `USLT`;
  M4A as a `TextInformationFrame` with id `USLT`; FLAC and Opus as a `VorbisComment` with key `LYRICS`.
- A subtitle file attached with `MediaItem.SubtitleConfiguration` survives the trip from the controller to the
  service, and its label is shown. **If the file has vanished, the video still plays.**
- ReplayGain is in `player.currentTracks` 17 ms into the next song. After a jump, `onTracksChanged` first
  reports no tracks at all, which must not be read as "no tag".
- Today's lyrics colors aren't readable: the dark lines have a contrast of 1.2:1 on Indigo, and white has 2.8:1
  on Mustard. Darkening the backdrop until text reaches 7:1 fixes this for every palette color, and lines in 60 % white then
  have at least 3.9:1, enough for their large bold type.

## Global Constraints

- Every Gradle command runs from `Musify/`. minSdk 26, target 37, JDK 17. Media3 modules all stay on `1.11.1`.
- No `INTERNET` permission and no other new permission.
- Ids: genre `"g:<name in lowercase>"`. Existing id formats don't change; `LIKED_ID` stays `"liked"`.
- `userdata.json`, `queue.json` and `place.json` from the current version must still load.
- Old Android versions: write the branch, but only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`.
- Design first, in the existing canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw),
  following its `Components` sheet. Never a new artifact.
- Theme tokens and existing components only. Screens stay stateless; wiring is in `MusifyApp.kt` and `MusifySheets.kt`.
- Original content only: test lyrics and subtitles are written for this project.
- A finished task deletes its BACKLOG row and updates the affected docs and their `last_updated`, in the same commit.
- Few commits: one at each **Commit** line. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
  must succeed before each. Work on a branch `richer-local-library`. Don't push or merge without being asked.
- Paths below start at `Musify/app/src/main/java/com/example/musify/`, and tests at `Musify/app/src/test/java/com/example/musify/`.

## Review Focus

1. **Messy lyrics files.** Windows-1252 or UTF-16 text, `\r\n`, lines out of order, several times on one line, an
   `[offset:]`, an empty or huge file. Expected: readable lyrics or none, never a crash or garbled text. Tests: Task 5.
2. **Files that change after the scan.** A deleted `.lrc` or `.srt`, or a song deleted while its lyrics load.
   Expected: the song or video plays on, without them. Test: Task 5 Step 7 and Task 3 Step 6.
3. **Mute and leveling together.** Mute a video, move on to a leveled song, unmute, turn the setting off mid-song.
   Expected: sound always returns, at the right level. Tests: Task 7.
4. **Odd genres.** `Rock;rock ; Jazz`, `(17)`, `<unknown>`, blank, 10,000 songs. Expected: each genre once, no empty
   ones, and the existing `MediaIndexTest.build_10kTracks_under2s` still passes. Tests: Task 2.
5. **Coming back to something that's gone.** The app is restored onto an album or playlist that was deleted, or the
   saved state is from an older version. Expected: the page closes by itself, or Home. Tests: Task 8.

## File Structure

| File | Responsibility | Task |
|---|---|---|
| `media/Genres.kt` (new) | Splits a genre tag into names | 2 |
| `media/Sidecars.kt` (new) | Matches `.lrc` and subtitle files to songs and videos | 3 |
| `ui/theme/ArtColor.kt` (new) | Picks a cover's color and makes it dark enough for text | 4 |
| `data/Lyrics.kt` (new) | `Lyrics`, parsing, text decoding, share text | 5, 6 |
| `media/Tags.kt` (new) | Finds lyrics and ReplayGain in Media3's tag entries | 5, 7 |
| `media/LyricsLoader.kt` (new) | Reads the lyrics of one song, with a small cache | 5 |
| `ui/components/ShareLyricsSheet.kt` (new) | Picks the lines to share | 6 |
| `playback/VolumeControl.kt` (new) | Combines mute, the setting and the tag into one volume | 7 |
| `navigation/NavigatorState.kt` (new) | Saves and restores the back stacks | 8 |

---

## Milestone A: More from each file

### Task 1: Designs and test media

**Files:** the canvas; `Musify/tools/make-test-media.sh`

| Frame | Change | Built in |
|---|---|---|
| `Search` | A "Genres" tile | Task 2 |
| `Browse` | The Genres list | Task 2 |
| `Lyrics` | Colors from the cover, darkened; coming lines in 60 % white; a Share button; a second state for lyrics without times | Tasks 4–6 |
| `ShareLyrics` (new) | The sheet for picking lines | Task 6 |
| `NowPlaying` | Lyrics card in the new colors | Tasks 4–5 |
| `VideoPlayer`, `OptionsSheet` | "Like" | Task 6 |
| `Settings` | "Level the volume" switch in Playback | Task 7 |

- [ ] **Step 1:** Update the frames with the existing tokens and components. Check each: nothing clipped, 48 dp targets, text contrast of 4.5:1 (3:1 for the large lyrics type).
- [ ] **Step 2:** Show the user the canvas and wait for their OK before the UI steps. The rules and tests of Tasks 2 to 8 can start meanwhile.
- [ ] **Step 3:** Extend `make-test-media.sh`. All lyrics are invented for the test.
  - Genres: Album One (A) `Rock`, Album Two `rock; Blues`, Test Artist B `Jazz`. The rest stay without.
  - Covers: a different solid color per album, one of them white and one near black.
  - `a-one-1.lrc` with times; `a-one-2.mp3` with plain lyrics in its tag; `a-one-3.lrc` in Windows-1252 with an `é`.
  - ReplayGain: `a-two-1.mp3` `REPLAYGAIN_TRACK_GAIN=-12.00 dB`, `a-two-2.mp3` `+3.00 dB`.
  - `landscape.srt` and `landscape.es.srt` next to `landscape.mp4`.
- [ ] **Step 4:** Run `bash tools/make-test-media.sh --push`. Expected: exit 0, and `adb shell content query --uri content://media/external/file --projection _display_name` lists the `.lrc` and `.srt` files.

### Task 2: Browse by genre (B-06)

**Files:**
- Create: `media/Genres.kt`. Test: `media/GenresTest.kt`, `media/MediaIndexTest.kt`, `data/LocalMusicRepositoryTest.kt`
- Modify: `media/MediaRows.kt`, `media/MediaStoreScanner.kt`, `media/MediaIndex.kt`, `data/model/Models.kt`, `data/MusicRepository.kt`, `data/LocalMusicRepository.kt`, `navigation/Navigator.kt`, `ui/components/Subtitles.kt`, `ui/screens/search/SearchScreen.kt`, `ui/screens/browse/BrowseScreen.kt`

**Interfaces — Produces:** `fun genresOf(raw: String?): List<String>`; `AudioRow.genre: String? = null`;
`CollectionType.Genre("Genre")`; `MediaIndex.genres` and `MusicRepository.genres: List<MediaCollection>`; `BrowseKind.Genres("Genres")`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// GenresTest
assertEquals(listOf("Rock", "Jazz"), genresOf("Rock;rock ; Jazz"))
assertEquals(listOf("R&B/Soul"), genresOf("R&B/Soul"))          // a slash is part of the name
listOf(null, "", " ; ", "<unknown>", "(17)", "17").forEach { assertEquals(emptyList<String>(), genresOf(it)) }
// MediaIndexTest.genres_mergeSpellings: songs tagged "Rock", "Rock", "rock; Blues"
assertEquals(listOf("g:blues" to 1, "g:rock" to 3), index.genres.map { it.id to it.trackIds.size })
assertEquals("Rock", index.collection("g:rock")!!.title)         // the most common spelling
// LocalMusicRepositoryTest.library_showsOnlySavedGenres
assertEquals(listOf("g:rock"), repository(saved = listOf("g:rock")).library.map { it.id }.filter { it.startsWith("g:") })
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*GenresTest' --tests '*MediaIndexTest' --tests '*LocalMusicRepositoryTest'`. Expected: compilation fails on `genresOf`.
- [ ] **Step 3:** Implement. Split on `;` and the NUL character. Genres sort by title, their songs stay in title order, and the cover is the first song's.
- [ ] **Step 4:** Scanner: on API 30+ add `Audio.Media.GENRE` to the projection. Below, read `Audio.Genres` and each genre's `Members` into a map from song id to names joined with `;`.
- [ ] **Step 5:** UI: the tile after Playlists, the list with `LibraryRow` and "12 songs", and the subtitle "Genre · 12 songs". The existing `CollectionScreen` shows the genre.
- [ ] **Step 6:** Run the full unit tests. Expected: PASS, including `build_10kTracks_under2s`. On the emulator: Search → Genres shows Blues, Jazz and Rock; Rock has 7 songs; saving it adds it to Your Library.

### Task 3: Subtitle files next to a video (B-17)

**Files:**
- Create: `media/Sidecars.kt`. Test: `media/SidecarsTest.kt`, `media/MediaIndexTest.kt`
- Modify: `media/MediaRows.kt`, `media/MediaStoreScanner.kt`, `media/LocalMediaLibrary.kt`, `media/MediaIndex.kt`, `data/model/Models.kt`, `playback/MediaItems.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`

**Interfaces — Produces:**
- `data class SidecarRow(val uri: String, val displayName: String, val folder: String)`; `suspend fun MediaStoreScanner.sidecars(): List<SidecarRow>`
- `data class SubtitleFile(val uri: String, val mimeType: String, val language: String?, val label: String)`
- `class Sidecars(rows: List<SidecarRow>)` with `fun lyricsUri(folder: String, displayName: String): String?` and `fun subtitles(folder: String, displayName: String): List<SubtitleFile>`
- `Track.lyricsUri: String? = null`, `Track.subtitles` and `Video.subtitles: List<SubtitleFile> = emptyList()`; `MediaIndex.build(..., sidecars: Sidecars = Sidecars(emptyList()))`

- [ ] **Step 1: Write the failing tests** for a video `Film.mp4` in `Movies/`:

```kotlin
// matches: "film.SRT" (label "film.SRT", language null), "Film.es.srt" ("es"), "Film.pt-BR.vtt" ("pt-BR")
// doesn't match: "Film 2.srt", "Film.srt" in "Movies/Other/", "Film.commentary-notes.srt", "Film.txt"
assertEquals(listOf(null, "es", "pt-BR"), sidecars.subtitles("Movies/", "Film.mp4").map { it.language })
assertEquals("application/x-subrip", sidecars.subtitles("Movies/", "Film.mp4")[0].mimeType)   // .vtt text/vtt, .ass and .ssa text/x-ssa
assertEquals("content://l", sidecars.lyricsUri("Music/", "Song.flac"))                        // from "song.lrc"
```

- [ ] **Step 2:** Run `--tests '*SidecarsTest'`. Expected: compilation fails on `Sidecars`.
- [ ] **Step 3:** Implement the matching with a map keyed by folder and lowercase name, so 10,000 songs stay fast. A language tag is 2 or 3 letters, optionally with `-` and a region. Exact names sort first.
- [ ] **Step 4:** `sidecars()` queries `MediaStore.Files.getContentUri("external")` for names ending in `.lrc`, `.srt`, `.vtt`, `.ass` or `.ssa` (`LIKE`, no `MEDIA_TYPE` filter: the subtitle type only exists from Android 11). In `scan()` it gets its own `scanOr`, so a failure here never costs the songs. No observer on all files: every new photo would cause a scan. A new subtitle file is found at the next scan or with "Scan now".
- [ ] **Step 5:** `Track.toMediaItem()` adds a `SubtitleConfiguration` per file (id = uri, with label and language, no selection flags). The two places that restore a queue, `onPlaybackResumption` and `PlayerViewModel`'s restore, use `index.track(id)?.toMediaItem()` and fall back to the stored item, because `StoredItem` has no subtitles.
- [ ] **Step 6:** Run the full unit tests. Expected: PASS. On the emulator: `landscape` offers both files under "Audio and subtitles", and choosing one shows its text, also after closing and reopening the app. Then run `adb shell rm /sdcard/Movies/MusifyTest/landscape.srt` and play it again. Expected: it plays.

**Commit:** `feat: browse by genre and read subtitle files`

## Milestone B: Color and lyrics

### Task 4: Colors from the cover (B-22)

**Files:**
- Create: `ui/theme/ArtColor.kt`. Test: `ui/theme/ArtColorTest.kt`
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `media/ArtworkLoader.kt`, `ui/components/Shell.kt`, `ui/screens/player/NowPlayingScreen.kt`, `ui/screens/player/LyricsScreen.kt`, `ui/screens/collection/CollectionScreen.kt`, `ui/screens/video/VideoPlayerScreen.kt`

**Interfaces — Produces:**
- `data class ArtSwatch(val color: Color, val population: Int, val vibrant: Boolean)`
- `fun pickArtColor(swatches: List<ArtSwatch>): Color?`; `fun readableBackdrop(color: Color): Color`; `fun contrast(a: Color, b: Color): Float`
- `suspend fun ArtworkLoader.color(uri: String): Color?`; `@Composable fun rememberBackdrop(artworkUri: String?, fallback: Color): Color`
- `val UpcomingLyrics = MusifyColors.Text.copy(alpha = 0.6f)`

- [ ] **Step 1: Write the failing tests.**

```kotlin
(MusifyColors.Covers + Color.White + Color.Black).forEach { cover ->
    val backdrop = readableBackdrop(cover)
    assertTrue(contrast(MusifyColors.Text, backdrop) >= 7f)
    assertTrue(contrast(UpcomingLyrics.compositeOver(backdrop), backdrop) >= 3f)
}
assertEquals(MusifyColors.Indigo, readableBackdrop(MusifyColors.Indigo))   // dark enough already: unchanged
// pickArtColor: the largest vibrant swatch, else the largest one, else null
```

- [ ] **Step 2:** Run `--tests '*ArtColorTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement. `readableBackdrop` lowers the HSV value and keeps hue and saturation. `ArtworkLoader.color` runs Palette on the `ArtworkSize.ROW` bitmap on its own dispatcher and caches the result per uri.
- [ ] **Step 4:** `rememberBackdrop` returns `readableBackdrop(fallback)` until the cover's color is known, then fades to it over 300 ms. Use it instead of `track.color` or `collection.color` for the backgrounds of the five places above. `CoverArt`'s generated covers keep their palette color.
- [ ] **Step 5:** Run the full unit tests. Expected: PASS. On the emulator, compare the album page, mini player, Now Playing and Lyrics with the frames for the white, the near-black and the orange cover.

### Task 5: Lyrics (B-14)

**Files:**
- Create: `data/Lyrics.kt`, `media/Tags.kt`, `media/LyricsLoader.kt`. Test: `data/LyricsTest.kt`, `media/TagsTest.kt`
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `AppContainer.kt`, `data/MusicRepository.kt` and `data/LocalMusicRepository.kt` (remove `lyrics()`), `data/PreviewData.kt`, `ui/screens/player/NowPlayingScreen.kt` (remove `fittedTo`: it bent the times of the old sample), `ui/screens/player/LyricsScreen.kt`, `MusifyApp.kt`

**Interfaces:**
- Consumes: `Track.lyricsUri` (Task 3), `UpcomingLyrics` and `rememberBackdrop` (Task 4).
- Produces: `data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)`; `fun parseLyrics(text: String): Lyrics?`; `fun decodeText(bytes: ByteArray): String`; `fun lyricsIn(tags: List<Metadata.Entry>): String?`; `class LyricsLoader(context)` with `suspend fun load(track: Track): Lyrics?`; `@Composable fun rememberLyrics(track: Track?): Lyrics?`. Both player screens take `lyrics: Lyrics?`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// parseLyrics
"[ti:X]\r\n[00:06.50]Two\r\n[00:02.00]One"   -> synced, [2000 "One", 6500 "Two"]
"[00:01.00][01:01.5]Chorus"                  -> [1000 "Chorus", 61500 "Chorus"]
"[offset:+500]\n[00:02.00]One"               -> [1500 "One"]     // a positive offset shows lines earlier
"[00:00.20]A\n[offset:900]"                  -> [0 "A"]          // never below 0
"[00:01.00]<00:01.00>Word <00:01.50>by word" -> [1000 "Word by word"]
"Plain\n\nwords"                             -> not synced, lines "Plain", "", "words"
"", "  \n ", "[ti:X]"                        -> null
// decodeText: UTF-8 with and without BOM, UTF-16 LE/BE with BOM, and Windows-1252 when it isn't valid UTF-8 ("caf\u00E9")
// lyricsIn: BinaryFrame USLT in encodings 0, 1, 2 and 3 with and without a description; TextInformationFrame USLT;
//   TXXX described USLT, LYRICS or UNSYNCEDLYRICS (any case); VorbisComment LYRICS, UNSYNCEDLYRICS or SYNCEDLYRICS.
//   With several, one with times wins. A cut-off BinaryFrame of 0 to 4 bytes gives null.
```

- [ ] **Step 2:** Run `--tests '*LyricsTest' --tests '*TagsTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement the rules. A `USLT` frame is: 1 byte encoding, 3 bytes language, a description that ends in NUL (two NULs for UTF-16), then the text.
- [ ] **Step 4:** Implement `LyricsLoader` on `Dispatchers.IO`: the `.lrc` file first, up to 512 KB; then the tags through `androidx.media3.inspector.MetadataRetriever`; `null` for videos and external files. Any `IOException`, `SecurityException` or `RuntimeException` means "try the next source", and cancellation is rethrown. Keep the last 20 results that were read without an error.
- [ ] **Step 5:** `rememberLyrics` returns null as soon as the track changes, so the old song's lines are never shown for the new one.
- [ ] **Step 6:** UI. With times: as designed, a tap seeks, coming lines use `UpcomingLyrics`. Without: every line in `MusifyColors.Text`, no following, no tapping, and the card shows the first 3 non-empty lines. When the next song has none, the open screen says "No lyrics for this song."
- [ ] **Step 7:** Run the full unit tests. Expected: PASS. On the emulator: One Song 1 follows and seeks, One Song 2 shows plain lyrics, One Song 3 shows `é` correctly, One Song 4 has no card. Then delete `a-one-1.lrc` with adb and play One Song 1 after a restart. Expected: it plays, without a card.

### Task 6: Share lyrics and like videos (B-15, B-16)

**Files:**
- Create: `ui/components/ShareLyricsSheet.kt`. Test: `data/LyricsTest.kt`, `data/LocalMusicRepositoryTest.kt`
- Modify: `data/Lyrics.kt`, `ui/screens/player/LyricsScreen.kt`, `ui/screens/video/VideoPlayerScreen.kt`, `ui/components/Sheets.kt`, `MusifySheets.kt`, `DeviceActions.kt`, `data/LocalMusicRepository.kt`, `MusifyApp.kt`

**Interfaces — Produces:** `fun shareText(lines: List<String>, title: String, artist: String): String`;
`fun toggleLine(picked: IntRange?, line: Int): IntRange?`; `AppSheet.ShareLyrics(track, lyrics)`;
`ItemActions.onToggleLike: (() -> Unit)?` and `ItemActions.liked: Boolean`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
assertEquals("One\nTwo\n\n“Song” by Artist", shareText(listOf("One", "Two"), "Song", "Artist"))
assertEquals("One\n\n“Song”", shareText(listOf("One"), "Song", "Unknown artist"))
// toggleLine: null+3 -> 3..3; 3..3+4 -> 3..4; 3..5+5 -> 3..4; 3..5+3 -> 4..5; 3..3+3 -> null
//   3..5+4 -> 4..4 (inside); 3..4+9 -> 9..9 (not a neighbour); 3..7+8 -> 8..8 (would be 6 lines)
// LocalMusicRepositoryTest.liked_holdsVideos: likes "t1" and "v1" -> collection("liked") is "Liked" and has both, "1 song, 1 video"
```

- [ ] **Step 2:** Run `--tests '*LyricsTest' --tests '*LocalMusicRepositoryTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement. The sheet opens on the line being sung, leaves out empty lines, and its **Share** button sends `text/plain` through `Intent.createChooser` after `pip?.beforeOwnScreen()`, as `DeviceActions.share` does.
- [ ] **Step 4:** Like: a pill next to "Add to playlist" on the video screen, and "Like" / "Remove from Liked" in the options sheet of songs and videos. Hidden for files opened from another app. Rename "Liked Songs" to "Liked" in the app, its previews and the canvas.
- [ ] **Step 5:** Run the full unit tests. Expected: PASS. On the emulator: share two lines and check the text in the chooser's preview; like a video, find it in Liked, and play it from there on the video screen.

**Commit:** `feat: lyrics, cover colors and liked videos`

## Milestone C: Playback and coming back

### Task 7: Level the volume (B-13)

**Files:**
- Create: `playback/VolumeControl.kt`. Test: `playback/VolumeControlTest.kt`, `media/TagsTest.kt`, `settings/SettingsMappingTest.kt`
- Modify: `media/Tags.kt`, `settings/Settings.kt`, `playback/SessionCommands.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`, `ui/screens/video/VideoArea.kt`, `ui/screens/settings/SettingsScreen.kt`, `MusifyApp.kt`

**Interfaces — Produces:** `fun replayGainDb(tags: List<Metadata.Entry>): Float?`;
`data class VolumeControl(val muted: Boolean = false, val level: Boolean = false, val gainDb: Float? = null) { val volume: Float }`;
`Settings.levelVolume: Boolean = false` (key `level_volume`); `MusifyCommands.MUTE` with a Boolean argument; `PlayerViewModel.setMuted(Boolean)`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
assertEquals(0.5012f, VolumeControl(level = true, gainDb = -6f).volume, 0.001f)
assertEquals(1f, VolumeControl(level = true, gainDb = 3f).volume)            // never louder than the file
assertEquals(1f, VolumeControl(level = true, gainDb = null).volume)
assertEquals(1f, VolumeControl(level = false, gainDb = -6f).volume)
assertEquals(0f, VolumeControl(muted = true, level = true, gainDb = -6f).volume)
assertTrue(VolumeControl(level = true, gainDb = -200f).volume > 0f)          // 0 means muted, so a broken tag stops at -24 dB
// replayGainDb: TXXX, VorbisComment and InternalFrame (M4A), any case. "-7.30 dB", "-7.3", "+3.00 dB".
//   The track gain wins over the album gain. Opus R128_TRACK_GAIN "-512" -> -2 + 5 = 3 dB. "abc", "NaN" -> null
```

- [ ] **Step 2:** Run `--tests '*VolumeControlTest' --tests '*TagsTest' --tests '*SettingsMappingTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement the rules.
- [ ] **Step 4:** The service becomes the only place that sets `player.volume`. It keeps one `VolumeControl` and applies it when the setting changes, on `MUTE`, and in `onTracksChanged`. An empty `Tracks` changes nothing; a video always has `gainDb = null`. `VideoArea`'s mute button and `unmute()` send `MUTE` instead of writing the volume. `volume == 0f` still means muted.
- [ ] **Step 5:** Settings → Playback: a switch "Level the volume" with "Plays loud songs quieter. Uses the ReplayGain tags in your files." Playback is now always shown, with or without an equalizer.
- [ ] **Step 6:** Run the full unit tests. Expected: PASS. On the emulator, read the volume from `adb shell dumpsys media.audio_flinger`. Expected with the switch on: Two Song 1 plays 12 dB lower, Two Song 2 is unchanged. Also: mute a video, let the queue move on to Two Song 1. Expected: it's heard, at the lowered level.

### Task 8: Come back to the same screen (B-25)

**Files:**
- Create: `navigation/NavigatorState.kt`. Test: `navigation/NavigatorStateTest.kt`
- Modify: `navigation/Navigator.kt` (`Route` and its types become `@Serializable`; `Navigator` can start from given stacks), `MusifyApp.kt`

**Interfaces — Produces:** `@Serializable data class NavigatorState(val tab: Tab, val stacks: Map<Tab, List<Route>>)`;
`fun Navigator.save(): NavigatorState`; `fun NavigatorState.restore(): Navigator`; `val NavigatorSaver: Saver<Navigator, String>` (JSON).

- [ ] **Step 1: Write the failing tests:** `roundTrip_keepsTabAndPages`, `restore_dropsFullScreenRoutes` (Library → Album → Now Playing → Queue comes back as Library → Album), `restore_brokenJson_startsAtHome`, `restore_missingOrWrongRoot_isRepaired` (each stack starts with its tab's root), and `everyRoute_survivesJson` (one instance of each route).
- [ ] **Step 2:** Run `--tests '*NavigatorStateTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement, and use `rememberSaveable(saver = NavigatorSaver) { Navigator() }` in `MusifyShell`. Nothing extra is needed for deleted pages: they already close themselves.
- [ ] **Step 4:** Run the full unit tests. Expected: PASS. On the emulator, with the **release** build (R8 must keep the serializers): open Library → Album Two and scroll, press Home, run `adb shell am kill com.example.musify`, and reopen from recents. Expected: Album Two at the same place. Repeat with Now Playing open. Expected: the page below it, with the mini player.

### Task 9: Files from another app that are in the library (B-58)

Today such a file always counts as a stranger: it can't be liked, and deleting it from the phone leaves it playing.

**Files:**
- Modify: `media/ExternalMedia.kt`, `MusifyApp.kt`. Test: `media/ExternalMediaTest.kt`

**Interfaces — Produces:** `fun libraryIdOf(uri: String): String?`

- [ ] **Step 1: Write the failing tests.**

```kotlin
assertEquals("t42", libraryIdOf("content://media/external/audio/media/42"))
assertEquals("v7", libraryIdOf("content://media/external_primary/video/media/7"))
assertEquals("t42", libraryIdOf("content://com.android.providers.media.documents/document/audio%3A42"))
listOf("content://media/external/images/media/1", "content://other.app/audio/media/42", "file:///x.mp3", "").forEach { assertNull(libraryIdOf(it)) }
```

- [ ] **Step 2:** Run `--tests '*ExternalMediaTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement. In `MusifyApp`, play `repository.track(id)` when there is one, and `toTrack()` otherwise. The label stays "Playing from another app".
- [ ] **Step 4:** Run the full unit tests. Expected: PASS. On the emulator, open `untagged-file` with `adb shell am start -a android.intent.action.VIEW -d content://media/external/audio/media/<id> -t audio/mpeg -n com.example.musify/.MainActivity`. Expected: Like is there; deleting the song also ends its playback and shows "Deleted “untagged-file”". Repeat with the media permission revoked. Expected: it plays as before.

**Commit:** `feat: level the volume and come back to the same screen`

### Task 10: Finish

- [ ] **Step 1:** Go through [FEATURES.md](../FEATURES.md) on the emulator with the release build, old features included: queue, picture-in-picture, sleep timer, headset resume.
- [ ] **Step 2:** Check every covered BACKLOG row is gone, and that ARCHITECTURE, CODEBASE ("Change lyric sync"), README (its "no lyrics yet" note and screenshots) and CLAUDE.md are right. Set this plan's `status` to `completed`.
- [ ] **Step 3:** Have a subagent review the whole branch in detail, then fix everything it finds.

**Commit:** `docs: finish plan 3` together with the review fixes.

---

## Left for later

| Rows | Why not now |
|---|---|
| B-01 to B-05, B-07 to B-12 | Need internet, an account or a network connection to another device, or only make sense with them |
| B-19 Android Auto and resume card, B-20 widget | Musify outside its own window. Both build on a `MediaLibraryService`, so they belong together. Suggested as **plan 4**. |
| B-18 crossfade | Needs a second player running alongside the first, which touches the queue, notification and sleep timer. Suggested for plan 4. |
| B-21 edit tags, B-57 keep playlists when ids change | Both change or depend on how files are identified. Editing also needs a tag-writing library. |
| B-23 mini player animation, B-24 tablet layouts, B-26 accessibility | One plan about the look, across every screen |
| B-27 to B-29 GitHub checks, screen tests, signed release | Project work, not features. The first runs on GitHub, and the last needs the user's signing key. |
| B-30 license | The user's choice |
| B-53 to B-55 other Android versions | Put off by the user |
