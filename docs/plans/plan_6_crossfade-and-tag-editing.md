---
title: Crossfade and tag editing - songs that flow into each other, and fixing wrong titles and covers
status: completed
last_updated: 2026-12-23
scope: The last two features in the backlog that work without internet. Lets one song fade into the next, and lets the user correct a song's or an album's title, artist, cover and other tags in the file itself. Covers B-18 and B-21. Everything else stays in docs/BACKLOG.md.
---

# Crossfade and Tag Editing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Songs can flow into each other without a pause, and wrong titles, artists and covers can be corrected in Musify, without ever risking the song itself.

**Architecture:** Crossfade happens inside the one player: a `CrossfadeSink` sits in front of Media3's audio output, holds the
last seconds of a song, and mixes them with the start of the next. The queue, notification, widget and car notice nothing.
Tags are written by plain functions that turn one file into a new one. The new file is checked before it replaces the
old one through MediaStore, and a backup is kept until that is done.

**Tech Stack:** what the app has now. **No new library and no new permission.**

**Spec:** the [Spec](#spec) section below, and the listed rows of [BACKLOG.md](../BACKLOG.md).

## Spec

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | What goes in this set | B-18 and B-21. The [last section](#left-for-later) says why the rest waits. |
| D2 | Crossfade choices | A setting with **Off** (default), **3, 6 or 12 seconds** |
| D3 | When songs don't fade | Videos, a song that repeats itself, "stop at end of track", and **songs that follow each other on the same album**, which play on as they were recorded. Next and Previous switch at once, as today. |
| D4 | Which song is shown during a fade | The new one, from the start of the fade |
| D5 | Where edits go | **Into the file itself**, so other apps and other phones see them too. Android asks for permission each time. Needs Android 11 or newer, like Delete. |
| D6 | What can be edited | One song: title, artist, album, track number, year, genre, cover. A whole album at once: name, year, genre, cover. |
| D7 | Which files | **MP3, M4A and FLAC.** Others, such as Ogg and Opus, don't show "Edit". A file whose tags Musify can't rewrite without losing something is left alone, with a message. |
| D8 | Where a new cover comes from | A picture on the phone, through Android's photo picker, which needs no permission. No search for covers online. |

### What was tested before writing this

Checked on 2026-12-23 on the Android 16 emulator, in a throwaway copy of Musify:

- **Crossfade works inside one player.** The recorded output of two tones with a 6 s fade kept the same loudness throughout, had no click,
  and no break in the sound. The backlog's idea of two players that take turns isn't needed.
- **The player follows by itself:** the next song became the current one 0.2 to 0.7 s after the fade began, as a normal automatic change.
  Pausing, going back, changing the speed, and removing the old song during a fade all worked.
- **"Stop at end of track" needs no special case:** the player then doesn't prepare the next song, so nothing fades.
- **Changing the next song shortly before a fade** empties the output for about 20 ms, because it was already decoded. The new song then fades in correctly.
- **Media3's own sample-rate converter isn't good enough:** two tones came out only 28 dB above the noise it added. So Task 2 has its own.
- **Leveling the volume must move into the sink:** today it changes the player's volume when the song changes, which would make the end of the old song jump.
  The tags it needs arrive with each song's audio format.
- **Writing a file:** Android asks once, and the write took 10 ms for 1 MB. The song kept its id. Its title was updated within 1.5 s, its cover at once.
- **But the album and artist get new ids** when their name changes, so a saved album or followed artist would be lost. Task 6 moves them.
- **Writing doesn't shorten the file by itself:** a smaller new version left the end of the old one behind.
- **Not tested yet:** songs with different sample rates in one fade, writing M4A and FLAC, the photo picker, and how a fade sounds on a real phone or over Bluetooth.

## Global Constraints

- Every Gradle command runs from `Musify/`. minSdk 26, target 37, JDK 17. Media3 modules all stay on `1.11.1`.
- No `INTERNET` permission, no other new permission, no new dependency.
- **With crossfade off, playback sounds and behaves as today.**
- **No edit may damage a song.** The audio data in the new file is byte for byte the old one's.
- `userdata.json`, `queue.json`, `place.json` and the settings of the current version must still load.
- Old Android versions: only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`.
- Design first, in the existing canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw),
  following its `Components` sheet. Never a new artifact.
- Theme tokens and existing components only. Screens stay stateless; wiring is in `MusifyApp.kt` and `MusifySheets.kt`. A new sheet needs a line in `sheets` of `ScreensTest`.
- Original content only, and no other service's name or branding.
- A finished task deletes its BACKLOG row and updates the affected docs and their `last_updated`, in the same commit.
- Few commits: one at each **Commit** line. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
  must succeed before each. Work on a branch `crossfade-and-tag-editing`. Don't push or merge without being asked.
- Paths below start at `Musify/app/src/main/java/com/example/musify/`, unit tests at `Musify/app/src/test/java/com/example/musify/`, and emulator tests at `Musify/app/src/androidTest/java/com/example/musify/`.

## Review Focus

1. **An edit that is interrupted:** the storage is full, the app is closed, or the memory card is taken out while the file is written. Expected: the old or the new file, never half of one,
   and the backup is offered at the next start. Tests: Task 5.
2. **Unusual files:** an M4A with its index before the sound, tags in an old version, a file that is named `.mp3` but isn't one, tags Musify doesn't know. Expected: everything else
   in the file survives, or the file isn't touched. Tests: Task 4.
3. **The queue changes during the last seconds of a song,** or shuffle, repeat or the crossfade setting does. Expected: the song that is really next fades in, and none is skipped or heard twice. Tests: Task 3.
4. **Very different neighbours:** mono and stereo, 44.1 and 48 kHz, a loud and a quiet song with leveling on, a song shorter than two fades. Expected: right pitch and speed, no jump in loudness. Tests: Tasks 2 and 3.
5. **The song that is edited is playing,** or is the next one. Expected: it goes on at the same place, with the new title and cover everywhere, also in the notification and the widget. By hand in Task 6.

## File Structure

| File | Responsibility | Task |
|---|---|---|
| `playback/Crossfade.kt` (new) | The rules: which songs fade, and for how long | 2 |
| `playback/Pcm.kt` (new) | Plain functions on sound: mixing, gain, sample rate and channels | 2 |
| `playback/CrossfadeSink.kt` (new) | Holds, mixes and passes on what the player decoded | 3 |
| `playback/PlaybackService.kt`, `VolumeControl.kt`, `MediaItems.kt`, `settings/Settings.kt`, `ui/screens/settings/SettingsScreen.kt` | Using it, and the setting | 3 |
| `media/tags/TagEdit.kt`, `Mp3Tags.kt`, `FlacTags.kt`, `Mp4Tags.kt` (new) | One file in, a file with other tags out. No Android types. | 4 |
| `media/tags/TagEditor.kt` (new), `DeviceActions.kt` | Permission, backup, check, write | 5 |
| `ui/components/EditTagsSheet.kt` (new), `Sheets.kt`, `MusifySheets.kt`, `userdata/UserDataOps.kt`, `media/ArtworkLoader.kt`, `player/PlayerViewModel.kt` | The form, and everything that must follow an edit | 6 |

---

## Milestone A: Crossfade

### Task 1: Designs

- [x] **Step 1:** Update the existing canvas. Add frames for: the crossfade row and its choices in Settings, "Edit" in a song's and an album's options, the form for a song and for an album, the form at 200% text and sideways, its error, and the offer to restore an interrupted edit.
- [x] **Step 2:** Update the `Components` sheet with the labelled text field. It is the field of the playlist dialog, with an error state.
- [x] **Step 3:** Show it to the user and wait for their OK.

### Task 2: The rules and the sound

**Files:** Create `playback/Crossfade.kt`, `playback/Pcm.kt`. Test: `playback/CrossfadeTest.kt`, `playback/PcmTest.kt`

**Interfaces — Produces:**
- `data class FadeItem(val id: String, val isVideo: Boolean, val albumId: String, val trackNumber: Int?, val durationMs: Long)`
- `fun fadeMs(seconds: Int, current: FadeItem, next: FadeItem): Long`: 0 when they don't fade
- `fun fadeGains(progress: Float): Pair<Float, Float>`: how loud the old and the new song are
- `class PcmConverter(fromRate: Int, fromChannels: Int, toRate: Int, toChannels: Int)` with `fun convert(samples: FloatArray): FloatArray` and `fun finish(): FloatArray`

- [x] **Step 1: Write the failing tests.**

```kotlin
val a = FadeItem("t1", false, "al1", 1, 200_000); val b = FadeItem("t2", false, "al2", 5, 180_000)
assertEquals(6_000, fadeMs(6, a, b)); assertEquals(0, fadeMs(0, a, b))
assertEquals(10_000, fadeMs(12, a.copy(durationMs = 20_000), b))                   // never more than half of either song
assertEquals(0, fadeMs(6, a, b.copy(albumId = "al1", trackNumber = 2)))            // follows on the album
assertEquals(6_000, fadeMs(6, a, b.copy(albumId = "al1", trackNumber = 7)))        // same album, but shuffled
assertEquals(0, fadeMs(6, a, a)); assertEquals(0, fadeMs(6, a, b.copy(isVideo = true)))
assertEquals(0, fadeMs(6, a, b.copy(durationMs = 0)))                              // unknown length
// fadeGains: 0 gives (1, 0), 1 gives (0, 1), and at every step old² + new² is 1, within 0.001
// PcmConverter, tones of 1320 and 9000 Hz, 48 to 44.1 kHz and back: the tones are 80 dB or more above everything else;
//   1 s stays 1 s within one frame, also when given in pieces of 1 to 5000 frames; mono becomes two equal channels,
//   and stereo to mono is their average
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*CrossfadeTest' --tests '*PcmTest'`. Expected: compilation fails on `fadeMs`.
- [x] **Step 3:** Implement. `fadeGains` is cosine and sine of a quarter turn. The converter is a windowed sinc with 32 points or more; when it lowers the rate, it first cuts off what the lower rate can't hold.
- [x] **Step 4:** Run them again. Expected: PASS.

### Task 3: The sink, the service and the setting

**Files:** Create `playback/CrossfadeSink.kt`. Modify `playback/PlaybackService.kt`, `VolumeControl.kt`, `MediaItems.kt`, `settings/Settings.kt`, `ui/screens/settings/SettingsScreen.kt`. Test: `playback/CrossfadeSinkTest.kt` (emulator), `VolumeControlTest.kt`, `SettingsMappingTest.kt`, `PlayerStateMappingTest.kt`

**Interfaces:**
- Consumes: Task 2.
- Produces: `class CrossfadeSink(out: AudioSink, seconds: () -> Int, gainDb: (Metadata?) -> Float?) : ForwardingAudioSink(out)`; `Settings.crossfadeSec: Int = 0`, stored as `crossfade_sec`; `val CROSSFADE_CHOICES = listOf(0, 3, 6, 12)`

- [x] **Step 1: Write the failing tests.** `CrossfadeSinkTest` plays 20 s tones, starting shortly before the end, and records what reaches the output with a `TeeAudioProcessor`. Run the players side by side, so that the whole class takes about a minute:

```kotlin
// fade_keepsTheLoudness: 440 to 880 Hz, 6 s: rms within 2 % throughout, no click, 6 s shorter than both songs together
// off_changesNothing: the recording equals the one of a player without the sink, byte for byte
// album_playsOn: tracks 1 and 2 of one album: no overlap and no silence between them
// otherFormat_keepsItsPitch: stereo 44.1 kHz to mono 48 kHz: the second tone has its own frequency and length
// queueChanged_beforeTheFade: the next song is replaced 7 s before the end: only the new one is heard
// pause, seekBack and speed during a fade; endOfTrack: the player stops at the end of the first song
// leveling_changesWithTheSong: -12 dB on the second song: the first one's end isn't quieter
```

- [x] **Step 2:** Run it with `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.musify.playback.CrossfadeSinkTest`. Expected: compilation fails on `CrossfadeSink`.
- [x] **Step 3:** Implement `CrossfadeSink`. What the prototype taught:
  - It accepts decoded sound until it holds the fade plus 2 s, copies it, and passes it on as the output takes it. That way nothing has to wait at the start of a song. With crossfade off it holds nothing back.
  - `handleDiscontinuity()` marks the end of a song and `configure()` follows it, before the next song's first sound. The config's timeline and period id say which `MediaItem` it is.
  - When the fade starts, call `out.handleDiscontinuity()` and pass on the mixed sound with the **new** song's times. That is what moves the player to the next song.
  - Cut the silence that encoders add (`encoderDelay`, `encoderPadding`) here, and pass on formats without them. Cut the delay only at the start of a song, not after a jump into it.
  - `playToEndOfStream`, `isEnded` and `hasPendingData` must count what is still held. `flush` drops it all.
  - The output keeps the format it was opened with until the next `flush`; other songs are converted to it.
  - It handles 16-bit and float sound. Anything else goes straight through, without a fade.
- [x] **Step 4:** `PlaybackService` builds the player with a `DefaultRenderersFactory` that wraps its sink. `Track.toMediaItem()` adds the album id and track number. Leveling moves from `VolumeControl` into the sink, which takes the gain from `format.metadata`; `VolumeControl` keeps mute. Turning leveling on or off is heard within a second, as today.
- [x] **Step 5:** Settings: "Crossfade" in the playback section, with the four choices, and the note "Songs of the same album play on without a fade." A change counts from the next song on.
- [x] **Step 6:** Run unit and emulator tests. Expected: PASS. On the emulator, with 6 s: let an album, a shuffled playlist and a queue with a video in the middle play over their song changes; watch the seek bar, the lyrics, the notification and the widget. Expected: all change once, at the start of the fade, and play counts go up by one for each song.

**Commit:** `feat: crossfade between songs` (deletes B-18)

---

## Milestone B: Editing tags

### Task 4: New tags for a file

**Files:** Create `media/tags/TagEdit.kt`, `Mp3Tags.kt`, `FlacTags.kt`, `Mp4Tags.kt`. Test: `media/tags/TagWritingTest.kt`, with tones of 1 s in `app/src/test/resources/`, made by a new `tools/make-tag-files.sh`

**Interfaces — Produces:**
- `data class TagEdit(val title: String? = null, val artist: String? = null, val album: String? = null, val trackNumber: String? = null, val year: String? = null, val genre: String? = null, val cover: CoverEdit = CoverEdit.Keep)`: null leaves a tag as it is, empty removes it
- `sealed interface CoverEdit { data object Keep; data object Remove; class Replace(val jpeg: ByteArray) }`
- `enum class TagFormat { Mp3, Flac, Mp4 }`, `fun tagFormat(start: ByteArray): TagFormat?`: by what is in the file, not by its name
- `fun writeTags(source: File, target: File, edit: TagEdit)`, throws `CantEditException` when something would be lost
- `fun audioHash(file: File): String`: of the sound alone, without any tags

- [x] **Step 1: Write the failing tests.** For each of the three formats:

```kotlin
// everyTag_isWritten: "Ünïcode ♪ 日本語" in title, artist and album comes back the same; an empty one is gone
// theRest_survives: lyrics, ReplayGain, a comment, a second picture and an unknown tag are still there, byte for byte
// theSound_isTheSame: audioHash(before) == audioHash(after), and an empty TagEdit changes nothing that can be read
// cover_isReplaced and cover_isRemoved; a file without any tags gets them
// Mp3: ID3v2.3 stays 2.3 (UTF-16, TYER) and 2.4 stays 2.4 (UTF-8, TDRC); "3/12" keeps its "/12"; an old ID3v1 block is updated too
// Mp3: version 2.2, or tags with unsynchronisation: CantEditException
// Mp4: with the index (moov) before the sound every chunk offset moves by the same amount, for stco and co64;
//      a fragmented file: CantEditException
// Flac: the seek table and stream info stay, and the last-block mark is on the last block
// a text file named song.mp3, an empty file and a file cut in half: CantEditException, and no target is left behind
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*TagWritingTest'`. Expected: compilation fails on `writeTags`. Implement one format after the other. Copy the sound as a stream; a FLAC can have 100 MB.
- [x] **Step 3:** Run it again. Expected: PASS. Then check the results with `ffprobe` and `ffmpeg -v error -i FILE -f null -`. Expected: the new tags, and no errors.

### Task 5: Writing it safely

**Files:** Create `media/tags/TagEditor.kt`. Modify `DeviceActions.kt`, `AppContainer.kt`. Test: `media/tags/TagEditorTest.kt` (JVM, with files instead of MediaStore), `media/TagEditingTest.kt` (emulator)

**Interfaces:**
- Consumes: Task 4.
- Produces: `class TagEditor(private val files: SongFiles, private val workDir: File)` with `suspend fun edit(uris: List<String>, edit: TagEdit): EditResult`, `fun interrupted(): List<String>` and `suspend fun restore(): Boolean`; `interface SongFiles { fun read(uri: String): InputStream; fun replace(uri: String, with: File); fun freeBytes(): Long }`; `EditResult(val changed: List<String>, val refused: List<String>, val failed: List<String>)`; `DeviceActions.edit(tracks: List<Track>, onAllowed: () -> Unit): (() -> Unit)?`, which asks Android first, and is null where editing isn't possible

- [x] **Step 1: Write the failing tests.**

```kotlin
// edit_replacesTheFile, and the work folder is empty afterwards
// newFileIsWrong: writeTags gives other sound (a fake): nothing is written, the song is in failed
// writeFails_halfway: replace throws after 1000 bytes: the old file is written back, and it equals the original
// writeAndRestoreFail: the backup stays, interrupted() names the song, and restore() brings it back
// notEnoughSpace: less free than twice the largest file: nothing is touched
// oneOfThreeIsRefused: the other two are still edited
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*TagEditorTest'`. Expected: compilation fails. Implement, song by song: copy the file to `workDir` as the backup, make the new one beside it, compare `audioHash`, replace, delete both.
- [x] **Step 3:** `replace` opens the song with `"rw"`, writes, **cuts the file to its new length**, and calls `fsync`. `workDir` is in `filesDir`, not in the cache, which Android may empty.
- [x] **Step 4:** `DeviceActions.edit` asks with `MediaStore.createWriteRequest`, one question for a whole album, the way `delete` does. It gives null before Android 11, for videos, the demo song, files from other apps, and types other than MP3, M4A and FLAC.
- [x] **Step 5:** At the start of the app, if `interrupted()` isn't empty: "Editing <title> was interrupted. Restore it?" Restoring asks Android for permission again.
- [x] **Step 6:** `TagEditingTest` on the emulator puts its own MP3, M4A and FLAC into `Music/MusifyTest`, which it may write without asking, edits them, and reads them back with MediaStore and Media3. Expected: the same id, the new tags, and Media3 plays each to its end.

### Task 6: The form, and everything that follows an edit

**Files:** Create `ui/components/EditTagsSheet.kt`. Modify `ui/components/Sheets.kt`, `MusifySheets.kt`, `MusifyApp.kt`, `media/ArtworkLoader.kt`, `media/LocalMediaLibrary.kt`, `player/PlayerViewModel.kt`, `playback/PlaybackService.kt`, `userdata/UserDataOps.kt`. Test: `userdata/UserDataOpsTest.kt`, `ui/components/TagFormTest.kt`, `ScreensTest.kt`

**Interfaces:**
- Consumes: Tasks 4 and 5.
- Produces: `data class TagForm(...)` with `fun changes(from: TagForm): TagEdit` and `fun errors(): Map<Field, String>`; `fun UserData.moved(from: String, to: String): UserData`; `ItemActions.onEdit: (() -> Unit)?`; `AppSheet.EditSong(track)` and `AppSheet.EditAlbum(album)`; `PlayerViewModel.onEdited(tracks: List<Track>)`

- [x] **Step 1: Write the failing tests.**

```kotlin
val user = UserData(savedIds = listOf("al1", "p5", "al2"), recentCollectionIds = listOf("al2", "al1"))
assertEquals(listOf("al9", "p5", "al2"), user.moved("al1", "al9").savedIds)
assertEquals(listOf("al2", "p5"), user.moved("al1", "al2").savedIds)               // it was already saved: once, at the newer place
assertEquals(listOf("al2"), user.moved("al1", "al2").recentCollectionIds)
// TagForm: only what was changed is in changes(); spaces at the ends are cut; an emptied title is an error;
//   the track number is 1 to 999 and the year 1000 to 2999, or empty
// ScreensTest: both forms in `sheets`; editForm_saveIsReachable at SPLIT with 200 % text after scrolling
```

- [x] **Step 2:** Run them. Expected: compilation fails on `moved`. Implement.
- [x] **Step 3:** The form: a `MusifySheet` with the cover, "Change cover" and "Remove cover", the fields, and Save. Save is off while nothing changed or a field has an error. An album's form starts with what most of its songs have, and only writes the fields that were changed. Typed text survives turning the phone and Android's question. Pictures come from `PickVisualMedia`, are cut to a square, at most 1000 px, and saved as JPEG.
- [x] **Step 4:** After a write, wait until MediaStore has read the file again (`GENERATION_MODIFIED` went up; at most 5 s), then scan. If the old album or artist has no songs left, `moved` gives its place in the saved and recent lists to the edited song's new one. An open page of an album that got a new id is replaced by the new one instead of closing.
- [x] **Step 5:** `ArtworkLoader.forget(uri)` drops the covers and colors of the edited songs, and a counter makes `rememberArtwork` and `rememberBackdrop` load again. The notification keeps its last cover by uri (`CacheBitmapLoader`), so it must forget it too.
- [x] **Step 6:** `onEdited` gives edited queue items their new title and artist. The one that is playing is loaded again at the same place, as with picked subtitles, because its bytes have moved. A song that is already decoded for a crossfade follows from the same reload.
- [x] **Step 7:** Messages: "Saved", "3 of 12 songs couldn't be changed", "This file's tags can't be changed safely", "Not enough storage".
- [x] **Step 8:** Run unit and emulator tests. Expected: PASS. On the emulator, with the three formats: edit a song that isn't playing, one that is, and one that is next during a crossfade; rename a saved album; change and remove a cover; refuse Android's question; close the app right after Save. Expected: everything shows the new tags, the likes and playlists still have the songs, and the album is still saved.

**Commit:** `feat: edit the tags and covers of songs and albums` (deletes B-21)

### Task 7: Finish

- [x] **Step 1:** Go through [FEATURES.md](../FEATURES.md) on the emulator with the release build, old features included, once with crossfade on.
- [x] **Step 2:** Check that the BACKLOG rows are right, and ARCHITECTURE (the sink, leveling, tag writing), CODEBASE (`media/tags/`, the new tests and script), FEATURES, README and CLAUDE.md. Add a screenshot of the form. Set this plan's `status` to `completed`.
- [x] **Step 3:** Have a subagent review the whole branch in detail, then fix everything it finds.

**Commit:** `docs: finish plan 6` together with the review fixes.

---

## Built differently

- **Covers after an edit:** no `ArtworkLoader.forget`. A cover's uri ends with the time of the file's last change, so every cache loads the new one by itself, also after edits by other apps.
- **The queue after an edit:** `PlaybackService` follows it, not `PlayerViewModel`, so it also works while the app is closed. `SongEditing` runs the edit.
- **An album only has "Edit" when all its songs can be edited.** Changing some of them would tear it apart.
- **Refused, with a message:** MP3 files with ID3 2.2, unsynchronisation, an extended header or two tags in a row, and M4A files in fragments or cut off.
- **All songs of an edit are opened for writing at its start,** and read through that. Otherwise Android's permission could end halfway, and a place recorded in an M4A file would be lost.
- **Hidden songs of an album are changed too,** and the form says how many there are.
- **After "Not now"**, the offer to restore a song also comes back after the next edit.
- **The year is written twice** where Android doesn't read the usual tag (FLAC, ID3 2.4).
- **One script** (`tools/make-test-tones.sh`) makes the small sounds for all tests.
- **`CrossfadeSink`** asks whether to level instead of for a gain, and reads the tags itself. Songs in different formats are only converted when they fade.

## Left for later

After this plan, no missing feature is left that works without internet. What stays:

| Rows | Why not now |
|---|---|
| B-01 to B-05, B-07 to B-12 | Need internet, an account or a network connection to another device, or only make sense with them |
| B-57 keep playlists when ids change | Still can't be reproduced. On 2026-12-23 even a memory card that Android had been told to forget came back with the same ids. It depends on tests with older Android versions (B-54). |
| B-53 to B-55 other Android versions | Put off by the user |
| B-27 GitHub checks, B-28 screenshot tests, B-29 signed release and baseline profile | Project work, not features. Checks run on GitHub, and a signed release needs the user's key. |
| B-30 license | The user's choice |
| B-61 Android Auto in a car | Needs the user's phone and car, or a download |
