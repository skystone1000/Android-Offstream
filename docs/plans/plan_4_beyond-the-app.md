---
title: Beyond the app - Android Auto, resume card, home-screen widget and picked subtitles
status: completed
last_updated: 2026-12-22
scope: The next set of backlog features, all of them working without internet. Lets people reach their music without opening Musify (Android Auto, Android's resume card, a home-screen widget), makes resuming with the app closed complete, and lets the user pick a subtitle file that Android hides. Covers B-19, B-20, B-59 and B-60. Everything else stays in docs/BACKLOG.md.
---

# Beyond the App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Play and control your music without opening Musify: from the home screen, from Android's own media card, and from the car.

**Architecture:** `PlaybackService` becomes a Media3 `MediaLibraryService`. A pure `BrowseTree` turns the
`MusicRepository` into the lists a car shows. The service can now load the library by itself, so nothing depends on the
app having been opened. The widget is a plain `AppWidgetProvider` that the service updates. Picked subtitle files are
stored per video in `UserData` and merged in by `LocalMusicRepository`. Rules are plain functions with JVM tests, as before.

**Tech Stack:** what the app has now. **No new library and no new permission.**

**Spec:** the [Spec](#spec) section below, and the listed rows of [BACKLOG.md](../BACKLOG.md).

## Spec

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | What goes in this set | B-19, B-20, B-59, B-60. The [last section](#left-for-later) says why the rest waits, crossfade included. |
| D2 | What the car shows | Four tabs, the most Android Auto allows: **Home** (All songs, then the quick picks), **Playlists**, **Albums**, **Artists**. Songs only, no videos. Search works, also by voice. |
| D3 | Who may read the library | Musify itself, Android's own controls and Android Auto. **For other apps nothing changes: they can't read your library.** |
| D4 | The widget | One resizable widget with two layouts: **wide** (4×1: cover, title, artist, play, next) and **tall** (4×2: also previous). Its color comes from the cover. Play brings back the last queue even with the app closed. A tap elsewhere opens Musify. |
| D5 | Picked subtitles | "Add a subtitle file…" in "Audio and subtitles". The file shows at once, is remembered for that video, and can be removed. It isn't copied: if it's moved or deleted, the video plays without it. |
| D6 | How Android Auto is checked | By an automated browse test on the emulator. **A real car, or Google's desktop simulator, needs the user** (a phone with Android Auto, or a download). It becomes a BACKLOG row. |

### What was tested before writing this

Checked on 2026-12-22 on the Android 16 emulator, in a throwaway copy of Musify:

- **Resume card:** with a `MediaLibraryService` it appears in the fully expanded Quick Settings after the app is swiped
  away, with title and artist, and its play button works. Media3 answers that request itself through `onPlaybackResumption`.
- **Browsing with the app closed** works. The library was ready 177 ms after the service asked for it (15 songs).
  It was refused at first: `onConnect` grants `DEFAULT_SESSION_COMMANDS`, which has no library commands.
- **Media3's defaults don't fit** (read from the library's code): for a library service they let any app read the lists, and an app that isn't
  "trusted" may get read-only player commands. So Task 4 sets both kinds of commands itself.
- **B-59's cause:** when a button starts the service, `library.index` is still null, because only `MusifyApp` starts a scan.
- **Widget:** a broadcast to `MediaButtonReceiver` with `PLAY_PAUSE` starts the last queue with the app closed, and pauses
  without a crash. That receiver ignores **next**; sending the key straight to `PlaybackService` works while it runs.
  Play with nothing to resume does nothing, and doesn't crash.
- **Picking a file:** Android's picker lists `.ass` files, can open in the video's folder, and the file stays readable
  after a restart. Its type is reported as `application/octet-stream`, so only the name says what it is.
- **Adding subtitles while playing:** `replaceMediaItem` **silently ignores** them, because the video's uri is the same. Adding the
  new item after the current one, seeking to it and removing the old one works: the same place, after a gap of about half a second.
- **B-57 can't be reproduced here:** moving, renaming, and deleting and copying back a file all kept its id on Android 16, and so did
  wiping MediaStore's data. It belongs with the tests on older versions (B-54).
- **Crossfade (B-18):** Media3 1.11.1 has none. Handing the running song to a second player repeated about 0.17 s of it, which is audible.

## Global Constraints

- Every Gradle command runs from `Musify/`. minSdk 26, target 37, JDK 17. Media3 modules all stay on `1.11.1`.
- No `INTERNET` permission, no other new permission, no new dependency.
- Existing ids and file formats don't change. `userdata.json`, `queue.json` and `place.json` from the current version must still load.
- Old Android versions: write the branch, but only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`.
- Design first, in the existing canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw),
  following its `Components` sheet. Never a new artifact.
- Theme tokens and existing components only. Screens stay stateless; wiring is in `MusifyApp.kt` and `MusifySheets.kt`.
- Original content only, and no other service's name or branding.
- A finished task deletes its BACKLOG row and updates the affected docs and their `last_updated`, in the same commit.
- Few commits: one at each **Commit** line. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
  must succeed before each. Work on a branch `beyond-the-app`. Don't push or merge without being asked.
- Paths below start at `Musify/app/src/main/java/com/example/musify/`, and tests at `Musify/app/src/test/java/com/example/musify/`.

## Review Focus

1. **Started by something other than the app.** A headset, the card, the widget or the car starts the service while the library
   isn't read yet, or media access was taken away. Expected: it plays within a few seconds or does nothing; it never loses the saved queue. Tests: Task 2.
2. **An app that shouldn't look.** Any app can connect to the service, because Android needs it exported. Expected: no titles,
   names or covers without the check of D3. Tests: Tasks 4 and 5.
3. **Android only asking what could be resumed**, after a restart for example. Expected: the player's shuffle, repeat and queue stay untouched. Test: Task 2 Step 5.
4. **A big or odd library in the car.** 10,000 songs, empty playlists, a playlist with only videos, a folder with `/` in its id, an item deleted
   since the list was shown. Expected: lists open, empty ones are left out, a missing song plays nothing and crashes nothing. Tests: Task 3.
5. **A widget that is out of date.** Android ends the app, the current song is deleted, or the widget is added before anything was played.
   Expected: play still works or opens Musify; never a dead button. Tests: Task 6.

## File Structure

| File | Responsibility | Task |
|---|---|---|
| `media/LibraryAccess.kt` (new) | Gets the library ready for the service, without the UI | 2 |
| `playback/BrowseTree.kt` (new) | The lists a car shows, and what a tap or a search plays | 3 |
| `playback/BrowseAccess.kt` (new) | Who may read the library | 4 |
| `media/ArtworkProvider.kt` (new) | Hands covers to those who may read the library | 5 |
| `widget/WidgetState.kt` (new) | What the widget shows | 6 |
| `widget/PlayerWidget.kt` (new) | The widget: drawing, buttons, updates | 6 |
| `ui/screens/video/SubtitlePicker.kt` (new) | Opens Android's picker and checks the file | 7 |

---

## Milestone A: Play without the app

### Task 1: Designs

**Files:** the canvas. Its version changed since plan 3, so list and read its files again before editing.

| Frame | Change | Built in |
|---|---|---|
| `Widget` (new) | Wide and tall, each: playing, paused with the app closed (no skip buttons), and nothing played yet (logo, "Tap to choose music"). Shown on a light and a dark wallpaper. System font, because widgets can't use downloaded fonts. | Task 6 |
| `TracksSheet` | A row "Add a subtitle file…" under Subtitles, and a remove button on a picked file | Task 7 |

- [ ] **Step 1:** Draw the frames with the existing tokens and components. Check each: nothing clipped, 48 dp targets, text contrast of 4.5:1.
- [ ] **Step 2:** Show the user the canvas and wait for their OK before the UI steps of Tasks 6 and 7. Tasks 2 to 5 have no design and can start meanwhile.

### Task 2: Resume completely with the app closed (B-59)

**Files:**
- Create: `media/LibraryAccess.kt`. Test: `media/LibraryAccessTest.kt`
- Modify: `AppContainer.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`

**Interfaces — Produces:**
- `suspend fun <T : Any> awaitLibrary(canRead: Boolean, value: Flow<T?>, timeoutMs: Long = 3_000, start: () -> Unit): T?`
- `suspend fun AppContainer.readyRepository(): LocalMusicRepository?`, which calls it with the granted permissions, `repository` and `library::start`

- [ ] **Step 1: Write the failing tests** with `runTest`:

```kotlin
// noAccess_returnsNull_andDoesNotScan: a scan without access finds only the demo pair, which would empty the queue
assertNull(awaitLibrary(canRead = false, value = MutableStateFlow("x")) { fail() })
// ready_returnsAtOnce_withoutANewScan
assertEquals("x", awaitLibrary(true, MutableStateFlow("x")) { fail() })
// notReady_startsAScan_andWaits: `start` sets the flow to "x" after 200 ms -> "x"
// tooSlow_givesUp: the flow stays null -> null, at virtual time 3_000
```

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*LibraryAccessTest'`. Expected: compilation fails on `awaitLibrary`.
- [ ] **Step 3:** Implement. "Access" is `mediaAccess(...) != MediaAccess.None`, as in `MusifyApp`.
- [ ] **Step 4:** `onPlaybackResumption` uses `readyRepository()` in place of `library.index.value`, for both `toRestorable` and `toMediaItems`. Null still means "keep every item". `PlayerViewModel.restoreLastSession` also resolves through the repository instead of the index, which Task 7 needs.
- [ ] **Step 5:** With `isForPlayback == false`, return the items and leave the player alone: no shuffle, repeat, playlist metadata or `savedOrder`.
- [ ] **Step 6:** Run the full unit tests. Expected: PASS. On the emulator: play `landscape` (it has `.srt` files), swipe the app away, and press play with `adb shell input keyevent KEYCODE_MEDIA_PLAY`. Open the video. Expected: "Audio and subtitles" lists both files. Repeat with the media permission revoked. Expected: no crash, and with the permission back the old queue is still there.

### Task 3: What the car shows

**Files:** Create: `playback/BrowseTree.kt`. Test: `playback/BrowseTreeTest.kt`

**Interfaces:**
- Consumes: `MusicRepository`, `PlayContext`.
- Produces:
  - `data class BrowseNode(val id: String, val title: String, val subtitle: String = "", val artworkUri: String? = null, val browsable: Boolean)`; what isn't browsable is playable
  - `data class PlayRequest(val tracks: List<Track>, val index: Int, val context: PlayContext)`
  - `class BrowseTree(repository: MusicRepository)` with `fun node(id: String): BrowseNode?`, `fun children(id: String): List<BrowseNode>?`, `fun request(id: String): PlayRequest?`, `fun search(query: String): List<BrowseNode>`, `fun requestFor(query: String): PlayRequest?`

Ids: `root`, `home`, `playlists`, `albums`, `artists`, `all`. A collection or artist keeps its own id. A song is
`<parent id>/<track id>`, split at the **last** slash, because folder ids contain slashes.

- [ ] **Step 1: Write the failing tests**, with the `row` and `index` helpers and a playlist `p5` of `t2, v1, t1`:

```kotlin
assertEquals(listOf("home", "playlists", "albums", "artists"), tree.children("root")!!.map { it.id })
assertEquals("all", tree.children("home")!!.first().id)
assertEquals(listOf("p5/t2", "p5/t1"), tree.children("p5")!!.map { it.id })       // no videos
// playlists_leaveOutEmptyOnes: Liked without songs, and a playlist with only a video, aren't listed
val request = tree.request("p5/t1")!!
assertEquals(listOf("t2", "t1") to 1, request.tracks.map { it.id } to request.index)
assertEquals(PlayContext("Playing from playlist", "Road", "p5"), request.context)
assertEquals("f:Music/Rock/", tree.request("f:Music/Rock//t1")!!.context.id)
listOf("p5/t99", "p99/t1", "nope", "").forEach { assertNull(tree.request(it)) }
assertNull(tree.children("al99"))
// requestFor: a name that is an artist's plays that artist; else a playlist or album with that name; else the songs found.
//   "" -> all songs from the first; "zzz" -> null
// children_of10kSongs_under2s, for "all"
```

- [ ] **Step 2:** Run `--tests '*BrowseTreeTest'`. Expected: compilation fails on `BrowseTree`.
- [ ] **Step 3:** Implement. Home is "All songs", then `quickPicks` without empty ones. Labels match those in `MusifyApp` ("Playing from album", "Playing from artist", and "Playing from your phone" with "Songs").
- [ ] **Step 4:** Run the full unit tests. Expected: PASS.

### Task 4: The library service (B-19)

**Files:**
- Create: `playback/BrowseAccess.kt`, `res/xml/automotive_app_desc.xml`. Test: `playback/BrowseAccessTest.kt`, `Musify/app/src/androidTest/java/com/example/musify/playback/BrowseServiceTest.kt` (the first instrumented test)
- Modify: `playback/PlaybackService.kt`, `playback/MediaItems.kt`, `AndroidManifest.xml`

**Interfaces:**
- Consumes: `readyRepository()` (Task 2), `BrowseTree` (Task 3).
- Produces: `fun mayBrowse(isOwnApp: Boolean, isTrusted: Boolean, isCar: Boolean, isNameVerified: Boolean): Boolean`; `fun BrowseNode.toMediaItem(): MediaItem`

- [ ] **Step 1: Write the failing tests.**

```kotlin
assertTrue(mayBrowse(isOwnApp = true, isTrusted = false, isCar = false, isNameVerified = false))
assertTrue(mayBrowse(isOwnApp = false, isTrusted = true, isCar = false, isNameVerified = false))
assertTrue(mayBrowse(isOwnApp = false, isTrusted = false, isCar = true, isNameVerified = true))
assertFalse(mayBrowse(isOwnApp = false, isTrusted = false, isCar = true, isNameVerified = false))   // claims to be the car
assertFalse(mayBrowse(isOwnApp = false, isTrusted = false, isCar = false, isNameVerified = true))
```

- [ ] **Step 2:** Run `--tests '*BrowseAccessTest'`. Expected: compilation fails on `mayBrowse`. Implement it.
- [ ] **Step 3:** Make the service a `MediaLibraryService` with a `MediaLibrarySession`. In `onConnect`: those who may browse get `DEFAULT_SESSION_AND_LIBRARY_COMMANDS` and `DEFAULT_PLAYER_COMMANDS`, and Musify also its own commands. Everyone else keeps the player commands of `super.onConnect`, with `DEFAULT_SESSION_COMMANDS`: **no library commands**, which the default would include. `isCar` is `isAutoCompanionController || isAutomotiveController`.
- [ ] **Step 4:** Implement `onGetLibraryRoot`, `onGetItem`, `onGetChildren` (with `page` and `pageSize`), `onSearch` and `onGetSearchResult` on `BrowseTree`. No library within the time limit is `ERROR_SESSION_SETUP_REQUIRED`, an unknown id is `ERROR_BAD_VALUE`. When the repository changes, call `notifyChildrenChanged` for the four tabs.
- [ ] **Step 5:** `onSetMediaItems`: items with a uri come from Musify and pass as they are. A single item without one is resolved with `request(id)`, or with `requestFor` when it has a search query. Set the playlist metadata and `recordCollection`, as `PlayerViewModel.play` does. Leave shuffle as it is.
- [ ] **Step 6:** Manifest: the service's intent filter also gets `androidx.media3.session.MediaLibraryService` and `android.media.browse.MediaBrowserService`. The application gets the meta-data `com.google.android.gms.car.application`, pointing to `automotive_app_desc.xml` with `<uses name="media"/>`.
- [ ] **Step 7:** `BrowseServiceTest` uses a `MediaBrowser`: the root has four tabs, "All songs" holds the demo song, and playing its id makes it the current item with "Playing from your phone". Run `./gradlew :app:connectedDebugAndroidTest`. Expected: PASS. It reinstalls the app, so run it before preparing the emulator for other checks.
- [ ] **Step 8:** Run the full unit tests. Expected: PASS. On the emulator with the **release** build: play a song, pause, swipe the app away, then `adb shell cmd statusbar expand-settings`. Expected: the card shows the song, and play resumes it. Do it again after `adb reboot`. Then recheck the notification, headset resume, sleep timer and mute.

### Task 5: Covers in the car

Today an item's artwork uri is the song file itself, which only Musify can read as a picture.

**Files:**
- Create: `media/ArtworkProvider.kt`. Test: `media/ArtworkProviderTest.kt`, `BrowseServiceTest.kt`
- Modify: `playback/MediaItems.kt`, `playback/BrowseAccess.kt`, `AndroidManifest.xml`

**Interfaces — Produces:** `fun artworkPath(artworkUri: String): String`; `fun mediaUriOf(path: String): String?`; the authority `${applicationId}.artwork`

- [ ] **Step 1: Write the failing tests.** The path round-trips for a song, a video and the demo song. `mediaUriOf` gives null for anything else: `""`, `"audio/abc"`, `"../databases"`, `"images/1"`.
- [ ] **Step 2:** Run `--tests '*ArtworkProviderTest'`. Expected: compilation fails on `artworkPath`.
- [ ] **Step 3:** Implement a read-only, exported provider. `openFile` checks `callingPackage`, which Android verifies, against Musify, the system's interface and Android Auto; anyone else gets a `SecurityException`. It loads the cover through the shared `ArtworkLoader` at 320 px and writes it as JPEG through `openPipeHelper`. No cover is a `FileNotFoundException`.
- [ ] **Step 4:** Only `BrowseNode.toMediaItem()` uses these uris. The player's own items keep theirs, because `ArtworkBitmapLoader` and `toStoredItem()` read them.
- [ ] **Step 5:** Extend `BrowseServiceTest`: the demo song's artwork uri opens and decodes to a bitmap. Run it and the full unit tests. Expected: PASS. Then run `adb shell content read --uri content://com.example.musify.artwork/<path of a song>`. Expected: refused with a `SecurityException`, because the shell isn't on the list.

**Commit:** `feat: resume card, Android Auto, and complete resuming with the app closed`

## Milestone B: Widget and subtitles

### Task 6: Home-screen widget (B-20)

**Files:**
- Create: `widget/WidgetState.kt`, `widget/PlayerWidget.kt`, `res/layout/widget_wide.xml`, `res/layout/widget_tall.xml`, `res/layout/widget_empty.xml`, `res/xml/player_widget.xml`, `res/drawable/ic_widget_{play,pause,next,previous}.xml`, `res/drawable/widget_background.xml`. Test: `widget/WidgetStateTest.kt`
- Modify: `playback/PlaybackService.kt`, `AndroidManifest.xml`, `res/values/strings.xml`

**Interfaces — Produces:**
- `data class WidgetState(val title: String, val artist: String, val artworkUri: String, val isPlaying: Boolean, val canSkip: Boolean)`
- `fun widgetState(current: StoredItem?, isPlaying: Boolean, stored: StoredSession?): WidgetState?`; null means nothing played yet
- `fun isTall(heightDp: Int): Boolean`, from 110 dp; `suspend fun PlayerWidget.Companion.update(context: Context, state: WidgetState?)`

- [ ] **Step 1: Write the failing tests.**

```kotlin
// serviceRunning_showsItsItem: current "A", playing -> title "A", isPlaying, canSkip
// appClosed_showsTheLastQueue: current null, stored [a, b] at 1 -> title "b", not playing, canSkip false
// fileFromAnotherApp_isShownWhilePlaying, and widgetState(null, false, null) == null
// storedIndexOutOfRange_isNotACrash: index 5 of 2 items -> the last one
```

- [ ] **Step 2:** Run `--tests '*WidgetStateTest'`. Expected: compilation fails on `widgetState`. Implement it.
- [ ] **Step 3:** `PlayerWidget` draws with `RemoteViews`: on Android 12+ both layouts by size, before that by `getAppWidgetOptions`. The cover is loaded at 256 px, because a widget's pictures have a size limit, and the background is `readableBackdrop` of the cover's color. Corners use the system's widget radius on Android 12+, else 12 dp. Every button has a content description.
- [ ] **Step 4:** Buttons. Play and pause: a broadcast to `MediaButtonReceiver` with `KEYCODE_MEDIA_PLAY_PAUSE`. Previous and next: `PendingIntent.getService` with the media key to `PlaybackService`, shown only while `canSkip`. Elsewhere, and everywhere while empty: opens `MainActivity`. All with `FLAG_IMMUTABLE`.
- [ ] **Step 5:** The service updates the widget when the item, `isPlaying` or the queue changes, and in `onDestroy` as "app closed". It does nothing when no widget is placed. `onUpdate` and a resize read the state themselves, from `container.session.load()`, inside `goAsync()`.
- [ ] **Step 6:** Run the full unit tests. Expected: PASS. On the emulator with the **release** build, in both sizes: play, pause, next, previous; swipe the app away and press play (Expected: the last queue goes on); a fresh install (Expected: "Tap to choose music" opens Musify); a white and a near-black cover; reboot. Compare with the frame.

### Task 7: Pick a subtitle file (B-60)

**Files:**
- Create: `ui/screens/video/SubtitlePicker.kt`. Test: `media/SidecarsTest.kt`, `userdata/UserDataOpsTest.kt`, `userdata/UserDataSerializerTest.kt`, `data/LocalMusicRepositoryTest.kt`
- Modify: `media/Sidecars.kt`, `userdata/UserData.kt`, `userdata/UserDataOps.kt`, `data/LocalMusicRepository.kt`, `playback/MediaItems.kt`, `player/PlayerViewModel.kt`, `ui/screens/video/TracksSheet.kt`, `ui/screens/video/VideoArea.kt`, `ui/screens/video/VideoPlayerScreen.kt`, `MusifyApp.kt`

**Interfaces — Produces:**
- `@Serializable data class StoredSubtitle(val uri: String, val name: String)`; `UserData.subtitles: Map<String, List<StoredSubtitle>> = emptyMap()`
- `fun UserData.addSubtitle(videoId: String, subtitle: StoredSubtitle): UserData`; `fun UserData.removeSubtitle(videoId: String, uri: String): UserData`
- `fun subtitleFile(uri: String, name: String, picked: Boolean): SubtitleFile?`; `SubtitleFile.picked: Boolean = false`
- `fun folderDocumentId(folder: String): String`; `PlayerViewModel.reloadCurrent(track: Track)`

- [ ] **Step 1: Write the failing tests.**

```kotlin
assertEquals("text/vtt", subtitleFile("content://x", "Film.es.VTT", true)!!.mimeType)      // language "es"
listOf("notes.txt", "film", "song.lrc").forEach { assertNull(subtitleFile("content://x", it, true)) }
assertEquals("primary:Movies/Trips", folderDocumentId("Movies/Trips/"))
// addSubtitle: newest first, the same uri only once, at most 5 a video; nothing for "ext:" ids
// removeSubtitle: the last one also removes the video's entry; forget("v1") drops its subtitles
// oldFile_withoutSubtitles_stillLoads (UserDataSerializerTest)
// repository_addsPickedFiles: video("v1") and track("v1") list the picked file first; a found file with the same name isn't listed twice
```

- [ ] **Step 2:** Run `--tests '*SidecarsTest' --tests '*UserDataOpsTest' --tests '*UserDataSerializerTest' --tests '*LocalMusicRepositoryTest'`. Expected: compilation fails.
- [ ] **Step 3:** Implement. `Track.toMediaItem()` gives the first picked file `C.SELECTION_FLAG_DEFAULT`, so it shows by itself. Files that were only found still don't.
- [ ] **Step 4:** The picker: `ACTION_OPEN_DOCUMENT` with type `*/*` and `EXTRA_INITIAL_URI` of the video's folder, then `takePersistableUriPermission`. Before it opens, call `pip?.beforeOwnScreen()` and pause; play on afterwards if it was playing. An unsupported file shows "Musify can't read this file. Choose an .srt, .vtt, .ass or .ssa file." Removing one also releases its permission.
- [ ] **Step 5:** `reloadCurrent`: add the new item after the current one, seek to it at the same position, remove the old one, and turn the text track type back on. **Not** `replaceMediaItem`; see [what was tested](#what-was-tested-before-writing-this).
- [ ] **Step 6:** UI: the "Audio and subtitles" button is now always there for library videos, because the sheet always offers something. Files from another app keep today's behaviour. Follow the `TracksSheet` frame.
- [ ] **Step 7:** Run the full unit tests. Expected: PASS. On the emulator, with a `.vtt` and an `.ass` file next to a video: pick each while it plays, in full screen, and with shuffle on. Expected: the text shows, the place and the rest of the queue stay the same, and no small window appears. Restart the app. Expected: it's still there. Delete the file with adb. Expected: the video plays without it. Pick a `.txt`. Expected: the message.

**Commit:** `feat: home-screen widget, and pick a subtitle file`

### Task 8: Finish

- [ ] **Step 1:** Go through [FEATURES.md](../FEATURES.md) on the emulator with the release build, old features included. The service changed most: check the notification, headset, sleep timer, picture-in-picture, mute, volume leveling and "open with".
- [ ] **Step 2:** Check that the four BACKLOG rows are gone, and add one: "Check Android Auto in a car or with Google's desktop simulator". Check that ARCHITECTURE (the service, the exported provider, who may browse), CODEBASE (the new `widget/` package, the instrumented test and its command), README and CLAUDE.md are right. Retake changed screenshots and add one of the widget. Set this plan's `status` to `completed`.
- [ ] **Step 3:** Have a subagent review the whole branch in detail, then fix everything it finds.

**Commit:** `docs: finish plan 4` together with the review fixes.

---

## Left for later

| Rows | Why not now |
|---|---|
| B-01 to B-05, B-07 to B-12 | Need internet, an account or a network connection to another device, or only make sense with them |
| B-18 crossfade | The simple way is audibly wrong (tested above). It needs two complete players that take turns, which touches the queue, notification, sleep timer and equalizer. It deserves a plan of its own, after this one has settled the service. |
| B-23 mini player animation, B-24 tablet layouts, B-26 accessibility | One plan about the look, across every screen. Suggested as **plan 5**. |
| B-21 edit tags | Writes to the user's own files, and needs a tag-writing library. A mistake there can't be undone. |
| B-57 keep playlists when ids change | Couldn't be reproduced on Android 16 (tested above). Decide after the tests on older versions, B-54. |
| B-27 to B-29 GitHub checks, screen tests, signed release | Project work, not features. The first runs on GitHub, and the last needs the user's signing key. |
| B-30 license | The user's choice |
| B-53 to B-55 other Android versions | Put off by the user |
