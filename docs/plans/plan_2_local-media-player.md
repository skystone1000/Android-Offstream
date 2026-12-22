---
title: Local music and video player with background video playback
status: completed
last_updated: 2026-12-22
scope: Turn Musify into an on-device player. It scans the device's music and videos with MediaStore and plays them through a Media3 MediaSessionService, so playback, including video audio, continues in the background with a media notification. Also covers picture-in-picture, playlists, likes, history, queue editing, a sleep timer, playback speed, video tracks and gestures, "Open with", share and delete, and settings. Songs and videos share one mixed queue. Replaces the sample catalog, keeping one demo song and one demo video. Everything left out is in docs/BACKLOG.md.
supersedes_sections: plan_1_compose-revamp.md §5 Phase 2 (real player behaviour) and Phase 3 (remote catalog). This plan uses on-device media instead of a remote catalog and DataStore instead of Room.
---

# Local Music and Video Player Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

> **Status note (2026-12-22):** everything here is built, but the step checkboxes were never ticked while
> working. The front matter is what counts. A later check of the code and the running app found one mistake, since
> fixed: the shuffle button on album and artist pages had its own state and could switch the player's shuffle off.
> Small differences: Search's Videos tile opens the Videos tab, some tests have slightly different names, and the
> `SmokeTest` was removed.

**Goal:** Musify finds every song and video on the device and plays them. Music, and optionally video,
keeps playing when the app is in the background, with a media notification. Video can also play in
picture-in-picture. Songs and videos can sit in the same queue.

**Architecture:** One Media3 `ExoPlayer` lives in a new `PlaybackService` (`MediaSessionService`) and plays
both audio and video items. The UI talks to it through a `MediaController`. `PlayerViewModel` keeps its
`StateFlow<PlayerState>` API, so the existing screens barely change. A `LocalMediaLibrary` reads MediaStore
into an immutable, pure-Kotlin `MediaIndex`. A thin `LocalMusicRepository` combines that index with
`UserData` (likes, playlists, history, kept in DataStore) and implements the existing `MusicRepository`
interface. Background video works because the session player keeps playing when the video surface
detaches: the video track is on only while the video player screen is showing. PiP is handled at the activity level.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose, Media3 1.11.1 (`exoplayer`, `session`, `ui`), DataStore 1.3.0
(typed with kotlinx-serialization-json 1.9.0, plus `datastore-preferences`), Navigation 3, coroutines 1.10.2, JUnit 4.

**Spec:** the user's request (2026-12-21): *"use the application as local music and video player which will load
all songs and video and play them also add the functionality to play video in background … and any surrounding
features"*, and the user's answers on 2026-12-22 (D1–D4, D7, D10–D12). Also read [ARCHITECTURE.md](../ARCHITECTURE.md), [CODEBASE.md](../CODEBASE.md) and [FEATURES.md](../FEATURES.md).
Background facts this plan relies on (checked 2026-12-21):
- **Android 17 audio hardening:** at targetSdk 37, an app in the background can play audio only from a
  foreground service with while-in-use capability. A Media3 `MediaSessionService` started while the app is
  visible qualifies. Resuming from the notification or a media key also qualifies. Playback in PiP counts as
  visible. Calls that break the rule fail silently. ([behavior-changes-17](https://developer.android.com/about/versions/17/behavior-changes-17))
- **Required manifest entries:** the service needs `foregroundServiceType="mediaPlayback"`, the
  `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` permissions, and the
  `androidx.media3.session.MediaSessionService` intent filter. ([background playback](https://developer.android.com/media/media3/session/background-playback))
- **Orientation on large screens:** at targetSdk 36+, orientation locks are ignored on screens with
  `sw >= 600dp`, so the fullscreen video layout must work in any orientation.

## Decisions

"Confirmed" means the user chose it on 2026-12-22. "Default" means they were shown it and didn't object.

| # | Decision | What this plan does | Status |
|---|---|---|---|
| D1 | What the running app shows | Media from the phone, plus **one demo song** (`res/raw/demo_song.mp3`) and **one demo video** (`res/raw/demo_video.mp4`). `SampleCatalog` and all its invented artists, albums, playlists, videos and lyrics are deleted. The demo items sit in a folder called `Demo`, which can be hidden in Settings → Folders like any other. | Confirmed |
| D2 | Where videos live | A 4th bottom tab, **Videos**: Home, Search, Videos, Your Library | Confirmed |
| D3 | Default background-video behaviour | `PictureInPicture` where supported, otherwise `PlayAudio`. The user can choose Pause, Keep playing audio, or Picture-in-picture in Settings. | Confirmed |
| D4 | Sign-in | Welcome/sign-in is removed. A permission **Onboarding** screen replaces it, and **Profile** becomes **Settings**. Real accounts are in the backlog (B-01 to B-04). | Confirmed |
| D5 | Persistence | DataStore with a JSON-serialized `UserData` (no Room, no KSP). This is fine up to tens of thousands of play counts; switch to Room if it gets slower. | Default |
| D6 | Artwork | No image library. `ArtworkLoader` uses `ContentResolver.loadThumbnail` (API 29+) or the album-art and video-thumbnail providers (API 26–28), with an in-memory LRU cache. `CoverArt` stays as the placeholder. | Default |
| D7 | Playing a video while music plays | **One mixed queue.** The video is added as the next item and starts right away. The rest of the queue stays and continues after it. Details below. | Confirmed |
| D8 | Leaving the video player with Back | `Pause` and `PictureInPicture` modes pause. `PlayAudio` keeps playing, and the mini player shows the video. | Default |
| D9 | A queue that reaches a video on its own while the app is in the background | Plays the video's sound, in every mode. The setting in D3 is only about *leaving* a video you are watching. | Default, follows from D7 |
| D10 | New screens and components | Designed first in the Claude Design canvas, in the existing theme, then built (Task 0). | Confirmed |
| D11 | Where the demo song and video come from | We generate both with a script, so there is no third-party license to follow (Task 1). They replace `audio.mp3` and `birds.mp4`, whose source nobody knows. | Confirmed |
| D12 | Which Android versions get tested | Only the existing emulator, `Medium_Phone_API_36.1` (Android 16). The code for other versions is still written, but not tested on them. The checks that are put off are in the backlog (B-53 to B-55). | Confirmed |

### How the mixed queue works (D7)

| When | What happens |
|---|---|
| Tap a video, nothing queued | A new queue with just that video |
| Tap a video while something is queued | It is inserted right after the current item and starts playing. When it ends, the queue goes on to the next item. |
| Tap a video that is already coming up | It moves up instead of appearing twice |
| Tap the video that is already playing | Opens the video player and doesn't restart it |
| Tap a song in a list | Unchanged: that list replaces the queue |
| Play next / Add to queue | Works for songs and videos alike |
| The queue moves from a video to a song while the video player is open | The screen changes to Now Playing |
| The queue moves from a song to a video while Now Playing or Lyrics is open | The screen changes to the video player |
| The queue reaches a video while you're on any other screen | Its sound plays, and the mini player shows it with a video badge. Tapping the mini player opens the video. |
| Shuffle is on | An inserted item still plays next. Media3's default shuffle order puts inserted items at a random place, which would skip songs, so the service uses its own `QueueShuffleOrder` (Task 8). |

**Suggested refinement, not in this plan until the user says yes: go back to the interrupted song.** As
confirmed, tapping a video halfway through a song abandons that song: after the video, the *next* song plays.
The refinement plays the video and then returns to the interrupted song at the same position. It would put
the video just *before* the current song instead of after it, and remember the song's position. Only Task 8
changes (`videoQueueAction`, `QueueShuffleOrder` and one stored position).

Other approaches considered: replacing the queue with the video loses the music queue, and a second player
for videos breaks background playback and gives two sets of notification controls.

## Global Constraints

- minSdk 26, compileSdk / targetSdk 37, JDK 17 toolchain. Don't change them.
- Every new library version goes in `Musify/gradle/libs.versions.toml`:
  - Media3 `1.11.1`: `media3-exoplayer`, `media3-session`, `media3-ui`
  - DataStore `1.3.0`: `datastore`, `datastore-preferences`
  - `kotlinx-serialization-json` `1.9.0`, with the `org.jetbrains.kotlin.plugin.serialization` plugin at version `kotlin` (2.2.10)
  - `kotlinx-coroutines-test` `1.10.2`
- No `INTERNET` permission and no network calls.
- Permissions:
  - `READ_EXTERNAL_STORAGE` with `android:maxSdkVersion="32"`
  - `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`
  - `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
  - No `POST_NOTIFICATIONS` request: media-session notifications are exempt.
- Id formats, which are stable and used in `UserData`:
  - track `"t<_ID>"`, video `"v<_ID>"`, album `"al<ALBUM_ID>"`, artist `"ar<ARTIST_ID>"`
  - folder `"f:<relative path>"` (for example `f:Music/Rock/`)
  - demo items use row id `-1`: song `"t-1"`, video `"v-1"`, folder `"f:Demo/"`
  - Liked Songs `"liked"`, user playlist `"p<epochMillis>"`
- Fallback text:
  - A missing or `<unknown>` artist is shown as `Unknown artist`, and a missing album as `Unknown album`.
  - A missing title uses the file's display name without its extension.
- Screens stay stateless with respect to the app. All wiring happens in `MusifyApp.kt` (see CODEBASE.md, "Conventions").
- Theme tokens only (`MusifyColors`, `Spacing`, `Radii`, typography). Dark only.
- **Design first (D10).** A new or visibly changed screen or component is built from its frame in the canvas
  (Task 0 lists which frame belongs to which task). Reuse the components in `ui/components/` before adding one.
  When the build shows that a frame needs to change, update the frame too. Each UI task's emulator check
  includes comparing a screenshot with the frame.
- **Backlog.** The task that finishes a row of [BACKLOG.md](../BACKLOG.md) deletes that row. A control that
  can't work yet isn't drawn; it gets a backlog row instead.
- Every task that changes architecture, a file's responsibility or a feature updates the matching section
  of `docs/ARCHITECTURE.md`, `docs/CODEBASE.md` or `docs/FEATURES.md`, and bumps that doc's `last_updated`
  (CLAUDE.md §3).
- Unit tests go in `Musify/app/src/test/java/com/example/musify/...` and run with
  `./gradlew :app:testDebugUnitTest` from `Musify/`. Pure logic gets unit tests. Service, MediaStore and UI
  behaviour is checked on the emulator with the test library from Task 1.
- "The emulator" always means `Medium_Phone_API_36.1` (D12). Don't report behaviour on another Android version as tested.

## Review Focus

1. **No media, or permission denied.** A fresh device with no files, permission denied once, permission
   denied permanently, or only partial video access on Android 14+. Expected: a clear empty or onboarding
   state with the right action (Allow / Open settings / Manage selection), never a blank screen or a crash.
   Tests: `MediaAccessTest` and `OnboardingActionTest` (Task 2), `LocalMusicRepositoryTest.emptyIndex_*` (Task 5).
2. **Files deleted, moved or unplayable while queued.** Expected: the player skips the broken item and shows
   "Couldn't play <title>". It stops after 3 failures in a row instead of looping. Missing items are hidden
   from playlists and likes and dropped from the restored session, but **not erased**: hiding a folder, removing an
   SD card or revoking access must not lose the user's likes and playlists. Tests: `ErrorPolicyTest` (Task 8),
   `LocalMusicRepositoryTest.*_skippingMissing` (Task 5), `UserDataOpsTest.forget_*` (Task 9), `SessionRestoreTest` (Task 11).
3. **Bad metadata.** Null or `<unknown>` artist and album, blank titles, `TRACK` values like `1004`
   (disc 1, track 4), zero duration, duplicate album names from different artists. Expected: readable
   fallbacks, correct track order, and albums kept apart by `ALBUM_ID`. Tests: `MediaIndexTest` (Task 4).
4. **Large libraries.** 10,000 tracks and 1,000 videos. Expected: the index builds off the main thread in
   under 2 s on the JVM, and lists scroll smoothly (lazy lists with stable keys). Test:
   `MediaIndexTest.build_10kTracks_under2s` (Task 4).
5. **Leaving the app during video.** Home, Recents, the screen turning off, rotation, PiP closed with its X,
   and process death while audio plays in the background. Expected: behaviour follows the chosen mode, and
   the notification and its controls keep working. Tests: `BackgroundActionTest` (Task 15), `PipAspectTest`
   (Task 16), plus the manual checklists in those tasks.
6. **Mixed queue edges.** A video tapped while shuffle is on, the same item queued twice, a video following a
   song while the screen is off, and a song following a video inside PiP. Expected: the tapped video plays next
   and nothing is skipped, the Queue screen doesn't crash on duplicates, and the right player screen shows on return.
   Tests: `VideoQueueActionTest` and `QueueShuffleOrderTest` (Task 8), `PlayerRouteTest` (Task 14).

---

## File structure

New files (under `Musify/app/src/main/java/com/example/musify/` unless noted):

| File | Responsibility |
|---|---|
| `MusifyApplication.kt` | `Application` subclass that owns `AppContainer` |
| `AppContainer.kt` | Manual dependency injection: an app `CoroutineScope`, `MediaStoreScanner`, `LocalMediaLibrary`, `UserDataRepository`, `SettingsRepository` |
| `media/MediaRows.kt` | `AudioRow`, `VideoRow`: raw MediaStore values (pure Kotlin) |
| `media/MediaStoreScanner.kt` | Queries `MediaStore.Audio` / `MediaStore.Video` into rows |
| `media/MediaIndex.kt` | Pure, immutable index: tracks, albums, artists, folders, videos, lookups, search |
| `media/LocalMediaLibrary.kt` | `StateFlow<MediaIndex>`, scanning state, `ContentObserver` with a debounced rescan |
| `media/MediaAccess.kt` | Which permissions to request on which SDK, and the access level that results (pure) |
| `media/ArtworkLoader.kt` | Thumbnails for audio and video URIs, with an LRU cache. `rememberArtwork(uri)` |
| `data/DemoMedia.kt` | The bundled demo song and demo video, as MediaStore-style rows |
| `data/PreviewData.kt` | Data for `@Preview`s: numbered copies of the demo song and video. Replaces `SampleCatalog`. |
| `data/LocalMusicRepository.kt` | `MusicRepository` over `MediaIndex` + `UserData` (pure) |
| `userdata/UserData.kt` | `@Serializable` `UserData`, `StoredPlaylist`, `StoredSession`, `StoredItem` |
| `userdata/UserDataOps.kt` | Pure reducers: likes, playlists, play counts, recents, video positions, pruning |
| `userdata/UserDataRepository.kt` | DataStore<UserData> with a JSON serializer. `data: StateFlow<UserData>`, `update { }` |
| `settings/Settings.kt` | `Settings` and `BackgroundVideoMode`, plus `SettingsRepository` (Preferences DataStore) |
| `playback/PlaybackService.kt` | `MediaSessionService`: ExoPlayer, session, notification, custom commands, play counting, saving the session |
| `playback/MediaItems.kt` | `Track`/`Video` to `MediaItem` conversion, and `PlayerSnapshot` to `PlayerState` (pure parts) |
| `playback/PlaybackPolicies.kt` | Pure: `ErrorPolicy`, `PlayTimeTracker`, `countsAsPlay`, `SleepTimer` maths |
| `playback/VideoQueue.kt` | Pure: `videoQueueAction`, what tapping a video does to the queue (D7) |
| `playback/QueueShuffleOrder.kt` | A `ShuffleOrder` that keeps "play next" next while shuffling |
| `playback/SessionCommands.kt` | Custom command names and argument keys shared by the service and the controller |
| `ui/pip/Pip.kt` | `PipHost` (activity side), `LocalPipHost`, `rememberIsInPipMode()`, `pipAspect()` |
| `ui/screens/onboarding/OnboardingScreen.kt` | Permission screen (replaces Welcome) |
| `ui/screens/browse/BrowseScreen.kt` | Songs / Albums / Artists / Folders / Playlists / Videos lists, sortable |
| `ui/screens/videos/VideosScreen.kt` | The Videos tab: folders, sort, grid/list, resume progress |
| `ui/screens/video/VideoPlayerScreen.kt` | Replaces `VideoScreen.kt`: the session player, controls, gestures, tracks, PiP and background handling |
| `ui/screens/settings/SettingsScreen.kt` | Replaces `ProfileScreen.kt` |
| `ui/components/TrackOptionsSheet.kt` | For a song, video, album or artist: Play next, Add to queue, Add to playlist, Go to album/artist, Share, Delete |
| `ui/components/PlaylistDialogs.kt` | Create, rename and delete-confirm dialogs, and the add-to-playlist picker |
| `Musify/tools/make-demo-media.sh`, `make_demo_video.py` | Already written. Generate the bundled demo song and video (D11). |
| `Musify/tools/make-test-media.sh` | Generates and pushes the tagged test library with ffmpeg, then triggers a media scan |

Modified: `AndroidManifest.xml`, `app/build.gradle.kts`, `libs.versions.toml`, `MainActivity.kt`, `MusifyApp.kt`,
`navigation/Navigator.kt`, `player/PlayerViewModel.kt`, `data/model/Models.kt`, `data/MusicRepository.kt`,
`ui/components/{CoverArt,Rows,Shell,Cards}.kt`, and the Home, Search,
SearchResults, Library, Collection, Artist, NowPlaying, Queue and Lyrics screens.
Deleted: `ui/screens/welcome/`, `ui/screens/profile/`, `ui/screens/video/VideoScreen.kt`, `data/SampleCatalog.kt`,
`res/raw/audio.mp3`, `res/raw/birds.mp4`. New: `res/raw/demo_song.mp3`, `res/raw/demo_video.mp4`.

---

## Milestone 0: Design

### Task 0: Design the new screens and components in the canvas

**Where:** the Claude Design canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw, private to
the user). Each screen is one `project/<Name>.dc.html` file, and `project/canvas.json` places them.
Read the canvas's own `SKILL.md` before editing. Existing frames keep the 390 × 844 size and the tokens in `ui/theme`.

**Frames:**

| Frame | New or changed | What it shows | Built in |
|---|---|---|---|
| `Onboarding` | New | Collage, headline, **Allow access**; a second state with **Open settings** | Task 2 |
| `Home` | Changed | Chips All / Music / Videos, "Recently played", "Recently added", "Your top artists", "Recent videos", and the state with only the demo items | Task 6 |
| `Search` | Changed | Six "Browse all" tiles | Task 6 |
| `Browse` | New | Songs list with sort, and the Folders list | Task 6 |
| `Library` | Changed | Playlists / Artists / Albums / Folders, saved items pinned, no download marks | Task 6 |
| `OptionsSheet` | New | The song sheet, and the album and artist version | Task 10 |
| `Playlists` | New | Create, rename and delete dialogs, and the add-to-playlist picker | Task 10 |
| `Queue` | Changed | Songs and videos together, swipe to remove, drag to reorder, **Save as playlist** | Task 11 |
| `PlayerSheet` | New | Now Playing's `⋯` sheet: sleep timer, speed, equalizer | Task 12 |
| `Videos` | New | The tab with folder chips, grid and list, duration badge, resume progress, the "some videos only" banner | Task 13 |
| `VideoPlayer` | Replaces `Video` | In the app's look: tangerine seek bar and play button, dark surfaces, a background tint from the video like Now Playing's. Portrait: controls, Add to playlist and Share, "More from this folder". Plus the audio and subtitles sheet. | Task 14 |
| `VideoFullscreen` | New, 844 × 390 | Controls in landscape, with the brightness and volume indicators | Task 14 |
| `Settings` | New | Library, Playback, Videos and About sections | Task 17 |
| `Components` | Changed | 4-tab bottom bar, mini player with a video badge and no device icon, `VideoRow`, `VideoCard`, sheet row, settings row with a choice, banner, video badge | Tasks 6–17 |

`Main` (Welcome) and `Profile` stay in the canvas, marked "Backlog: B-01" and "Backlog: B-03".

- [ ] **Step 1:** Make or update the frames above, reusing the markup and tokens of the existing ones.
- [ ] **Step 2:** Render every frame and check it: no clipped or overlapping text, one tangerine accent action per screen, touch targets of 48 dp or more, and body text contrast of at least 4.5:1.
- [ ] **Step 3:** Show the user the canvas and wait for their OK before Task 2. Tasks 1, 3, 4 and 5 have no UI and can start meanwhile.

## Milestone A: Find the media

### Task 1: Build setup, test harness, demo media and test media

**Files:**
- Modify: `Musify/gradle/libs.versions.toml`, `Musify/build.gradle.kts`, `Musify/app/build.gradle.kts`
- Modify: `player/PlayerViewModel.kt`, `ui/screens/video/VideoScreen.kt` (file names only)
- Create: `res/raw/demo_song.mp3`, `res/raw/demo_video.mp4`, `Musify/tools/make-test-media.sh`, `Musify/app/src/test/java/com/example/musify/SmokeTest.kt`

**Interfaces:**
- Produces: the catalog aliases `libs.media3.session`, `libs.datastore`, `libs.datastore.preferences`,
  `libs.kotlinx.serialization.json`, `libs.kotlinx.coroutines.test`, and the plugin `libs.plugins.kotlin.serialization`.

- [ ] **Step 1:** Bump `media3` to `1.11.1` and add the libraries and plugin from Global Constraints. Apply
  `kotlin.serialization` (apply false at the root, applied in `:app`). Add `testImplementation(libs.kotlinx.coroutines.test)`.
- [ ] **Step 2:** Add `SmokeTest` with `@Test fun arithmetic() = assertEquals(4, 2 + 2)`.
- [ ] **Step 3:** Run `./gradlew :app:testDebugUnitTest :app:assembleDebug`. Expected: BUILD SUCCESSFUL, 1 test passed, and the existing app still runs its demo track on the emulator. The Media3 1.8 → 1.11 bump must not break `VideoScreen`.
- [ ] **Step 4:** Write `tools/make-test-media.sh` (bash, `set -euo pipefail`, takes `--push`). The ffmpeg
  commands below were checked with ffmpeg 8.1.1. It generates into `tools/out/` (git-ignored):
  - **Music:** 12 MP3s, 95 s sine tones, ID3v2.3 tags.
    - Artists: `Test Artist A` (albums `Album One` tracks 1–4, `Album Two` tracks 1–3), `Test Artist B`
      (`Album One` tracks 1–3, to check that same-named albums stay separate), `Test Artist C` (single, no album tag).
    - Embedded cover art comes from `-f lavfi -i color=c=0xE2543B:s=500x500 -frames:v 1 cover.png`, mapped
      with `-map 0:a -map 1:v -c:v mjpeg -disposition:v attached_pic`.
  - **Edge cases:** `untagged-file.mp3` (no tags), `ringtone-short.mp3` (10 s, which the 30 s filter must hide),
    `corrupt.mp3` (4 KB from `/dev/urandom`), and `disc-track.mp3` with `-metadata track=4 -metadata disc=1`.
  - **Videos:**
    - `landscape.mp4`: `testsrc2=size=1280x720:rate=30:duration=40`, libx264 + aac
    - `portrait.mp4`: 720x1280, 20 s
    - `two-tracks.mkv`: two aac tracks tagged `language=eng` and `language=spa`, plus an `srt` subtitle track with 2 cues
    - `corrupt.mp4`: random bytes
  - **With `--push`:** `adb push` music to `/sdcard/Music/MusifyTest/` and videos to `/sdcard/Movies/MusifyTest/`,
    then run `adb shell content call --uri content://media --method scan_volume --arg external_primary`.
- [ ] **Step 5:** Run `bash Musify/tools/make-test-media.sh --push`, then
  `adb shell content query --uri content://media/external/audio/media --projection _id:title:artist:album`.
  Expected: the tagged titles are listed.
  MediaStore may title a video by its file name and ignore the container's title tag (checked on API 36.1 with an MKV), so expect `two-tracks` rather than the tagged title.
- [ ] **Step 6:** Replace the bundled demo files by running `Musify/tools/make-demo-media.sh`. Both scripts already exist and were run
  with ffmpeg 8.1.1, Pillow 12.2 and numpy 2.4 (about 15 s). They write to `res/raw/`:
  - `demo_song.mp3`: 40.2 s, 630 KB, a soft chord melody.
  - `demo_video.mp4`: 20 s, 1280 × 720, H.264/AAC, 1.2 MB. It uses the app's own look: `CoverArt` covers swiping past, the Now Playing
    background tint, the Musify logo, and tangerine level bars that follow the song.

  - The colors in `make_demo_video.py` are copied from `MusifyColors`. If the palette changes, change them there too and run the script again.
  - Point `R.raw.audio` at `R.raw.demo_song` in `PlayerViewModel.kt` and `R.raw.birds` at `R.raw.demo_video` in `VideoScreen.kt`, then delete `audio.mp3` and `birds.mp4`.
  - Run the app. Expected: any sample track plays the new song, and the Video screen plays the new clip.
  - Update the docs that name the old files or the 7-second length: README, ARCHITECTURE, CODEBASE and FEATURES.
  - Commit with `chore: replace demo media with generated files`.
- [ ] **Step 7:** Add `tools/out/` to `Musify/.gitignore`. Commit the rest with `build: bump Media3 to 1.11.1, add session, DataStore, serialization and test harness`.

### Task 2: Media access and onboarding

**Files:**
- Create: `media/MediaAccess.kt`, `ui/screens/onboarding/OnboardingScreen.kt`, `test/.../media/MediaAccessTest.kt`, `test/.../media/OnboardingActionTest.kt`
- Modify: `AndroidManifest.xml` (permissions above), `MusifyApp.kt` (gate), `navigation/Navigator.kt` (remove `signedIn`, `signIn`, `signOut`)
- Delete: `ui/screens/welcome/WelcomeScreen.kt`

**Interfaces:**
- Produces:
  - `enum class MediaAccess { Full, AudioOnly, VideoOnly, PartialVideo, None }`
  - `fun requiredPermissions(sdkInt: Int): List<String>`
  - `fun mediaAccess(sdkInt: Int, granted: Set<String>): MediaAccess`
  - `enum class OnboardingAction { Request, OpenSettings }`
  - `fun onboardingAction(askedBefore: Boolean, shouldShowRationale: Boolean): OnboardingAction`
  - `@Composable fun rememberMediaAccess(): State<MediaAccess>`, re-checked on `ON_RESUME`
  - `@Composable fun OnboardingScreen(action: OnboardingAction, onAllow: () -> Unit, onOpenSettings: () -> Unit)`

- [ ] **Step 1: Write the failing tests**

```kotlin
// MediaAccessTest
@Test fun api26_requestsReadExternalOnly() = assertEquals(listOf(READ_EXTERNAL_STORAGE), requiredPermissions(26))
@Test fun api33_requestsAudioAndVideo() = assertEquals(listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO), requiredPermissions(33))
@Test fun api34_addsVisualUserSelected() = assertEquals(listOf(READ_MEDIA_AUDIO, READ_MEDIA_VIDEO, READ_MEDIA_VISUAL_USER_SELECTED), requiredPermissions(34))
@Test fun api32_readExternalGranted_isFull() = assertEquals(MediaAccess.Full, mediaAccess(32, setOf(READ_EXTERNAL_STORAGE)))
@Test fun api34_onlyUserSelected_isPartialVideo() = assertEquals(MediaAccess.PartialVideo, mediaAccess(34, setOf(READ_MEDIA_VISUAL_USER_SELECTED)))
@Test fun api34_audioPlusUserSelected_isPartialVideo() = assertEquals(MediaAccess.PartialVideo, mediaAccess(34, setOf(READ_MEDIA_AUDIO, READ_MEDIA_VISUAL_USER_SELECTED)))
@Test fun api33_audioOnly() = assertEquals(MediaAccess.AudioOnly, mediaAccess(33, setOf(READ_MEDIA_AUDIO)))
@Test fun nothingGranted_isNone() = assertEquals(MediaAccess.None, mediaAccess(36, emptySet()))
// OnboardingActionTest
@Test fun firstTime_requests() = assertEquals(OnboardingAction.Request, onboardingAction(askedBefore = false, shouldShowRationale = false))
@Test fun deniedOnce_requestsAgain() = assertEquals(OnboardingAction.Request, onboardingAction(true, true))
@Test fun deniedPermanently_opensSettings() = assertEquals(OnboardingAction.OpenSettings, onboardingAction(true, false))
```
(Permission names are string constants, for example `"android.permission.READ_MEDIA_AUDIO"`, so the tests run on the JVM.)

- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests "*MediaAccessTest" --tests "*OnboardingActionTest"`. Expected: FAIL (unresolved references).
- [ ] **Step 3:** Implement `MediaAccess.kt`. `PartialVideo` means video access comes only through `READ_MEDIA_VISUAL_USER_SELECTED`, whatever the audio state is.
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Build `OnboardingScreen`:
  - Reuse the Welcome collage and `MusifyLogo`.
  - Headline: "Your music and videos, all in one place."
  - Body: "Musify plays the songs and videos stored on this phone. Allow access to get started."
  - Primary button: **Allow access**, or **Open settings** when the action is `OpenSettings`.
  - `askedBefore` is a `SettingsRepository` flag (Task 6). Until Task 6 lands, keep it in `rememberSaveable`.
- [ ] **Step 6:** Gate `MusifyApp`:
  - `MediaAccess.None` shows `OnboardingScreen`. Request permissions with `rememberLauncherForActivityResult(RequestMultiplePermissions())`.
    `OpenSettings` launches `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` with `package:<pkg>`.
  - Any other access level shows the app.
  - Remove Navigator's sign-in API and the Profile "Log out" call. Profile is replaced in Task 17; until then, delete its Log out button.
- [ ] **Step 7:** Check on the emulator with `adb shell pm revoke com.example.musify android.permission.READ_MEDIA_AUDIO`
  (and the same for VIDEO), then launch. Expected: Onboarding appears. Allow, and the app opens. Deny twice, and the button becomes **Open settings**.
- [ ] **Step 8:** Docs: FEATURES ("Sign-in gate" becomes "Media access"), ARCHITECTURE (the MusifyApp gate), CODEBASE (onboarding row, welcome removed). Commit with `feat: request media access with an onboarding screen`.

### Task 3: MediaStore scanner

**Files:**
- Create: `media/MediaRows.kt`, `media/MediaStoreScanner.kt`, `test/.../media/MediaRowsTest.kt`

**Interfaces:**
- Produces:
  - `data class AudioRow(val id: Long, val title: String?, val displayName: String, val artist: String?, val artistId: Long, val album: String?, val albumId: Long, val durationMs: Long, val rawTrack: Int?, val year: Int?, val dateAddedSec: Long, val sizeBytes: Long, val mimeType: String?, val folder: String, val uri: String? = null)`
  - `data class VideoRow(val id: Long, val title: String?, val displayName: String, val durationMs: Long, val width: Int, val height: Int, val sizeBytes: Long, val dateAddedSec: Long, val mimeType: String?, val folder: String, val uri: String? = null)`
    - `uri` is null for MediaStore rows, whose uri is built from the id. Only the demo rows set it (Task 5).
  - `fun trackNumberOf(raw: Int?): Int?`, which returns `raw % 1000`, or null for null, 0 or negative
  - `fun folderOf(relativePath: String?, dataPath: String?): String`, which returns `relativePath` on API 29+; otherwise the parent directory of `dataPath`, relative to `/storage/emulated/0/`, with a trailing `/`
  - `class MediaStoreScanner(resolver: ContentResolver) { suspend fun audio(): List<AudioRow>; suspend fun videos(): List<VideoRow> }`, both run on `Dispatchers.IO`

- [ ] **Step 1: Write the failing tests:** `trackNumberOf(1004) == 4`, `trackNumberOf(7) == 7`, `trackNumberOf(0) == null`, `trackNumberOf(null) == null`,
  `folderOf("Music/Rock/", null) == "Music/Rock/"`, `folderOf(null, "/storage/emulated/0/Music/Rock/a.mp3") == "Music/Rock/"`, `folderOf(null, null) == ""`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement the rows and helpers.
  - Audio query: `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI`, selection `IS_MUSIC != 0`, sorted by `TITLE`.
  - Video query: `MediaStore.Video.Media.EXTERNAL_CONTENT_URI`.
  - Projection: the row fields, plus `RELATIVE_PATH` (API 29+) or `DATA` (API 26–28).
  - Read columns with `getColumnIndexOrThrow` once, outside the loop.
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Add a temporary debug log of row counts in `MainActivity`. With the Task 1 library pushed, expect 16 audio rows (`corrupt.mp3` may be missing, because MediaStore can skip unreadable files) and 4–5 video rows. Remove the log afterwards.
- [ ] **Step 6:** Commit with `feat: read audio and video rows from MediaStore`.

### Task 4: MediaIndex (pure)

**Files:**
- Create: `media/MediaIndex.kt`, `test/.../media/MediaIndexTest.kt`
- Modify: `data/model/Models.kt`

**Interfaces:**
- Consumes: `AudioRow`, `VideoRow`, `trackNumberOf` (Task 3).
- Produces (models):
  - `Track` gains `uri: String = ""`, `trackNumber: Int? = null`, `year: Int? = null`, `dateAddedSec: Long = 0`,
    `folder: String = ""`, `isVideo: Boolean = false`, `artworkUri: String? = null`.
  - `CollectionType` gains `Folder("Folder")`.
  - `Video` becomes `data class Video(val id: String, val title: String, val uri: String, val durationMs: Long, val width: Int, val height: Int, val sizeBytes: Long, val folder: String, val dateAddedSec: Long, val color: Color)`
    with `fun Video.asTrack(): Track` (`isVideo = true`, `artistNames = folder name`, `collectionId = "f:$folder"`).
  - `fun paletteColor(key: String): Color = MusifyColors.Covers[abs(key.hashCode()) % MusifyColors.Covers.size]`
  - `SearchResults` gains `videos: List<Video>`, and `isEmpty` takes it into account.
  - `Category` stays until Task 5 removes it with the sample catalog.
- Produces (index): `class MediaIndex(val tracks: List<Track>, val albums: List<MediaCollection>, val artists: List<Artist>, val folders: List<MediaCollection>, val videos: List<Video>)` with
  - `fun track(id: String): Track?`, `fun video(id: String): Video?`, `fun artist(id: String): Artist?`, `fun collection(id: String): MediaCollection?` (albums and folders),
    `fun tracksOf(c: MediaCollection): List<Track>`, `fun tracksByArtist(artistId: String): List<Track>`, `fun albumsByArtist(artistId: String): List<MediaCollection>`,
    `fun search(query: String): SearchResults`
  - `companion object { val Empty: MediaIndex; fun build(audio: List<AudioRow>, video: List<VideoRow>, audioBaseUri: String, videoBaseUri: String, minTrackDurationMs: Long = 30_000, excludedFolders: Set<String> = emptySet()): MediaIndex }`
  - Rules:
    - `uri = row.uri ?: "$audioBaseUri/$id"`.
    - `track(id)` also resolves video ids, returning `video(id)?.asTrack()`, so queues, playlists and the session handle both kinds the same way. `tracks` still holds songs only.
    - Album track order: `trackNumber`, then `title`. Folder track order: `title`. Artists are ordered by name, ignoring case.
    - An album's owner is its most common artist name.
    - `Artist.monthlyListeners` is reused as the artist's **track count** (rename it to `trackCount` in this task and update `ArtistScreen`'s subtitle to "N songs").
    - Excluded folders match by prefix. A track shorter than `minTrackDurationMs` is dropped unless `durationMs == 0` (unknown duration is kept) or the row has its own `uri` (so the demo song always stays, even with a 60 s limit).
    - Lookups use `HashMap`s built once in `build`.

- [ ] **Step 1: Write the failing tests** (`MediaIndexTest`, rows made with a `row(...)` helper that has defaults):

```kotlin
@Test fun nullOrUnknownArtist_fallsBack() { val i = build(row(artist = null), row(id = 2, artist = "<unknown>")); assertEquals(listOf("Unknown artist", "Unknown artist"), i.tracks.map { it.artistNames }) }
@Test fun blankTitle_usesDisplayNameWithoutExtension() = assertEquals("my song", build(row(title = " ", displayName = "my song.mp3")).tracks.single().title)
@Test fun albumsWithSameNameDifferentIds_stayApart() = assertEquals(2, build(row(id = 1, album = "Album One", albumId = 10), row(id = 2, album = "Album One", albumId = 11)).albums.size)
@Test fun albumTracks_sortedByTrackNumberThenTitle() { val i = build(row(id = 1, title = "B", rawTrack = 2, albumId = 5), row(id = 2, title = "A", rawTrack = 1004, albumId = 5)); assertEquals(listOf("t2", "t1"), i.tracksOf(i.collection("al5")!!).map { it.id }) }
@Test fun shortTracks_hidden_unknownDurationKept() = assertEquals(listOf("t2"), build(row(id = 1, durationMs = 10_000), row(id = 2, durationMs = 0)).tracks.map { it.id })
@Test fun rowWithOwnUri_keepsIt_andIgnoresMinDuration() { val t = build(row(id = -1, durationMs = 7_000, uri = "android.resource://x/1")).tracks.single(); assertEquals("t-1", t.id); assertEquals("android.resource://x/1", t.uri) }
@Test fun track_resolvesVideoIds() { val t = MediaIndex.build(emptyList(), listOf(videoRow(id = 5)), A, V).track("v5")!!; assertTrue(t.isVideo) }
@Test fun excludedFolder_hidesItsTracksAndFolder() { val i = build(row(folder = "Recordings/"), excluded = setOf("Recordings/")); assertTrue(i.tracks.isEmpty()); assertTrue(i.folders.isEmpty()) }
@Test fun ids_followGlobalFormat() { val t = build(row(id = 7, albumId = 3, artistId = 9, folder = "Music/")).tracks.single(); assertEquals("t7", t.id); assertEquals("al3", t.collectionId); assertEquals(listOf("ar9"), t.artistIds); assertEquals("content://media/external/audio/media/7", t.uri) }
@Test fun search_matchesTitleArtistAlbumFolderAndVideo_ignoringCase() { /* one row per field; query "rock" */ }
@Test fun search_blank_isEmpty() = assertTrue(build(row()).search("  ").isEmpty)
@Test fun build_10kTracks_under2s() { val rows = (1..10_000L).map { row(id = it, albumId = it % 800, artistId = it % 300) }; val ms = measureTimeMillis { MediaIndex.build(rows, emptyList(), A, V) }; assertTrue("took $ms ms", ms < 2_000) }
```
- [ ] **Step 2:** Run `--tests "*MediaIndexTest"`. Expected: FAIL.
- [ ] **Step 3:** Implement the model changes and `MediaIndex`. Keep the app compiling until Task 5: give `SampleCatalog.videos` the new `Video` shape, and have `VideoScreen`'s list show `folder` and `durationMs.formatDuration()` in place of `artist` and `length`.
- [ ] **Step 4:** Run all unit tests. Expected: PASS.
- [ ] **Step 5:** Commit with `feat: build an immutable MediaIndex from MediaStore rows`.

### Task 5: Live library, repository and app wiring

**Files:**
- Create: `data/DemoMedia.kt`, `data/PreviewData.kt`, `MusifyApplication.kt`, `AppContainer.kt`, `media/LocalMediaLibrary.kt`, `data/LocalMusicRepository.kt`, `userdata/UserData.kt` (models only, persistence comes in Task 9), `test/.../data/LocalMusicRepositoryTest.kt`
- Modify: `AndroidManifest.xml` (`android:name=".MusifyApplication"`), `data/MusicRepository.kt`, `data/model/Models.kt` (remove `Category`), `MusifyApp.kt`, and every screen's `@Preview`
- Delete: `data/SampleCatalog.kt`, `SampleMusicRepository`

**Interfaces:**
- Consumes: `MediaIndex` (Task 4), `MediaStoreScanner` (Task 3).
- Produces:
  - `object DemoMedia { fun audio(packageName: String): AudioRow; fun video(packageName: String): VideoRow; fun isDemo(id: String): Boolean }`
    - Both rows: `id = -1`, `folder = "Demo/"`, `dateAddedSec = 0`, `uri = "android.resource://$packageName/${R.raw.demo_song}"` (or `R.raw.demo_video`).
      Refer to the files through `R.raw`, so release resource shrinking keeps them.
    - Song: title `Demo song`, artist `Musify`, album `Musify demo`, 40 180 ms. Video: title `Demo video`, 1280 × 720, 20 000 ms.
    - `isDemo` is true for `"t-1"` and `"v-1"`.
  - `object PreviewData { val index: MediaIndex; val repository: MusicRepository; val lyrics: List<LyricLine> }`: 12 copies of the demo song
    ("Demo song 1" to "Demo song 12", in 3 albums by 2 artists) and 4 of the demo video. It is used only in `@Preview` functions, so R8 drops it from release builds.
  - The new `MusicRepository` (replaces the old shelf properties):
    ```kotlin
    interface MusicRepository {
        fun track(id: String): Track?; fun video(id: String): Video?; fun artist(id: String): Artist?
        fun collection(id: String): MediaCollection?            // album, folder, "liked", user playlist
        fun tracksOf(collection: MediaCollection): List<Track>
        fun popularTracks(artistId: String): List<Track>          // play count desc, then title; max 5
        fun discography(artistId: String): List<MediaCollection>
        val allTracks: List<Track>; val albums: List<MediaCollection>; val artists: List<Artist>
        val folders: List<MediaCollection>; val playlists: List<MediaCollection>   // Liked Songs first
        val quickPicks: List<MediaCollection>    // Liked Songs, then recentlyPlayed, then recentlyAdded; distinct; max 8
        val recentlyPlayed: List<MediaCollection>   // UserData.recentCollectionIds order, existing only, max 10
        val recentlyAdded: List<MediaCollection>    // albums by newest track dateAddedSec, max 10
        val topArtists: List<Artist>                // summed play counts desc, then track count; max 10
        val library: List<LibraryItem>              // playlists, albums, artists, folders
        val videos: List<Video>
        val hasDeviceMedia: Boolean                 // any song or video other than the demo items
        fun lyrics(trackId: String): List<LyricLine>   // LocalMusicRepository returns emptyList()
        fun search(query: String): SearchResults
    }
    ```
  - `class LocalMusicRepository(index: MediaIndex, user: UserData) : MusicRepository` (pure)
  - `data class UserData(...)`, exactly as in Task 9's Interfaces
  - `class LocalMediaLibrary(scanner: MediaStoreScanner, resolver: ContentResolver, settings: Flow<Settings>, scope: CoroutineScope) { val index: StateFlow<MediaIndex>; val scanning: StateFlow<Boolean>; fun start(); fun rescan() }`
    - Every scan result is `DemoMedia` rows followed by the scanner's rows.
    - `start()` registers a `ContentObserver` (`notifyForDescendants = true`) on both content URIs. Changes are debounced by 1 000 ms before rescanning.
    - It also rebuilds when `minTrackDurationSec` or `excludedFolders` change.
    - Until Task 6 lands, use `flowOf(Settings())`.
  - `class AppContainer(app: Application)`, accessed as `(context.applicationContext as MusifyApplication).container`
  - `LibraryItem` loses `downloaded`, and `LibraryItem.OfCollection` covers folders.

- [ ] **Step 1: Write the failing tests** (`LocalMusicRepositoryTest`):
  `emptyIndex_everyListEmpty_andLikedSongsStillPresent`, `likedSongs_listsLikedTracksNewestFirst_skippingMissing`,
  `userPlaylist_resolvesTrackIdsInOrder_skippingMissing`, `quickPicks_distinctMax8_likedFirst`,
  `recentlyPlayed_ignoresUnknownIds`, `popularTracks_ordersByPlayCountThenTitle_max5`,
  `topArtists_ordersBySummedPlayCounts`, `search_includesVideos`, `lyrics_isEmpty`, `userPlaylist_canMixSongsAndVideos`, `hasDeviceMedia_falseWithOnlyDemoItems`.
  `DemoMediaTest`: `isDemo_onlyForDemoIds`, `bothRows_buildIntoIndex`.
- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement `LocalMusicRepository`. Then delete `SampleCatalog` and `SampleMusicRepository`, and point every `@Preview` at `PreviewData`. To keep the screens compiling, rename the shelf properties they read (`jumpBackIn` → `recentlyPlayed`, `madeForYou` → `recentlyAdded`, `popularArtists` → `topArtists`) and take the category tiles off Search until Task 6 adds the new ones.
- [ ] **Step 4:** Run the tests. Expected: PASS.
- [ ] **Step 5:** Wire it into `MusifyApp`.
  - Collect `library.index` and `userData.data` (a `MutableStateFlow(UserData())` stub until Task 9).
  - `val repository = remember(index, user) { LocalMusicRepository(index, user) }`.
  - Call `library.start()` once access isn't `None`.
  - In `MusifyApp`'s signature, `repository` stops being a parameter with a default. Previews pass `PreviewData.repository` directly to the screens.
- [ ] **Step 6:** Commit with `feat: live local media library behind MusicRepository` (Home and Search are adapted in Task 6, so they may show partial content until then).

### Task 6: Settings store, Home, Search, Browse and Library on local data

**Files:**
- Create: `settings/Settings.kt`, `ui/screens/browse/BrowseScreen.kt`, `test/.../settings/SettingsMappingTest.kt`
- Modify: `navigation/Navigator.kt`, `MusifyApp.kt`, `ui/screens/home/HomeScreen.kt`, `ui/screens/search/SearchScreen.kt`, `ui/screens/search/SearchResultsScreen.kt`, `ui/screens/library/LibraryScreen.kt`, `ui/screens/artist/ArtistScreen.kt`

**Interfaces:**
- Produces:
  - `enum class BackgroundVideoMode { Pause, PlayAudio, PictureInPicture }`
  - `data class Settings(val backgroundVideo: BackgroundVideoMode = BackgroundVideoMode.PictureInPicture, val resumeVideos: Boolean = true, val minTrackDurationSec: Int = 30, val excludedFolders: Set<String> = emptySet(), val askedForMedia: Boolean = false)`
  - `fun Preferences.toSettings(): Settings`, where an unknown enum name falls back to the default
  - `class SettingsRepository(store: DataStore<Preferences>) { val settings: StateFlow<Settings>; suspend fun update(transform: (Settings) -> Settings) }`
  - `enum class BrowseKind(val label: String) { Songs, Albums, Artists, Folders, Playlists, Videos }` and `Route.Browse(val kind: BrowseKind)`
  - `@Composable fun HomeScreen(repository: MusicRepository, onOpenCollection: (String) -> Unit, onOpenArtist: (String) -> Unit, onOpenProfile: () -> Unit, onOpenLibrary: () -> Unit, onPlayVideo: (Video) -> Unit, onRescan: () -> Unit, hour: Int = LocalTime.now().hour)`. `onOpenVideos` is removed; `onOpenProfile` is renamed to `onOpenSettings` in Task 17.
  - `@Composable fun BrowseScreen(kind: BrowseKind, repository: MusicRepository, player: PlayerState, onBack: () -> Unit, onPlayTracks: (List<Track>, Int) -> Unit, onOpenCollection: (String) -> Unit, onOpenArtist: (String) -> Unit, onPlayVideo: (Video) -> Unit, onTrackOptions: (Track) -> Unit)`

- [ ] **Step 1: Write the failing tests:** `emptyPreferences_giveDefaults`, `unknownBackgroundMode_fallsBackToPictureInPicture`, `excludedFolders_roundTrip`, `minDuration_roundTrip`.
- [ ] **Step 2:** Run them. Expected: FAIL. Then implement `Settings.kt` (`preferencesDataStore(name = "settings")` in `AppContainer`) and run them. Expected: PASS.
- [ ] **Step 3:** Update **Home**:
  - Chips: All, Music, Videos. **Videos** shows only the video shelf. Remove the Podcasts empty state, the Videos icon and the Notifications icon.
  - Sections: the quick-pick grid, then "Recently played", "Recently added", "Your top artists", and "Recent videos" (10 newest by `dateAddedSec`).
  - A section with no items is hidden.
  - When `!repository.hasDeviceMedia`, a card at the top says "No songs or videos found on this phone yet. Here's a demo of each." with a **Rescan** button (`library.rescan()`). The demo items show below it. If the user has also hidden the `Demo` folder, the card says "No songs or videos found on this phone yet."
  - Until Task 14, `onPlayVideo` pushes the existing `Route.Video`, which still plays the demo clip.
- [ ] **Step 4:** Update **Search**:
  - "Browse all" shows six `CategoryTile`s, one per `BrowseKind`, using fixed palette colors. Each opens `Route.Browse`.
  - Remove "Start browsing".
  - `SearchResults` adds a **Videos** filter chip and section.
  - The `onOpenCategory` index pool in `MusifyApp` is deleted.
- [ ] **Step 5:** Build **BrowseScreen**. It has a `BackBar` with the kind's label and a sort toggle:
  - Songs: Title / Artist / Date added. Albums: Title / Artist. Videos: Date added / Title / Duration.
  - Lists are lazy with `key = id`. Songs plays the full sorted list from the tapped index.
- [ ] **Step 6:** Update **Library**:
  - Filters: Playlists, Artists, Albums, Folders (Downloaded is removed). Remove the download marks.
  - The Recents sort orders by the `UserData.recentCollectionIds` index, then title.
  - The **+** button is hidden until Task 10.
- [ ] **Step 7:** Check on the emulator with the test library. Expected:
  - Home shows the albums under "Recently added".
  - Search for "test artist b" returns 3 songs.
  - Browse → Folders lists `Music/MusifyTest/`.
  - `ringtone-short` is hidden, and `Demo song` is not.
  - With the test library removed (`adb shell rm -r /sdcard/Music/MusifyTest /sdcard/Movies/MusifyTest`, then the scan command from Task 1), Home shows the demo card.
- [ ] **Step 8:** Docs: FEATURES (Home, Search, Browse, Library), CODEBASE (`settings/`, `browse/`), ARCHITECTURE (data layer). Commit with `feat: home, search, browse and library from on-device media`.

### Task 7: Artwork

**Files:**
- Create: `media/ArtworkLoader.kt`
- Modify: `ui/components/CoverArt.kt`, `ui/components/Rows.kt`, `ui/components/Shell.kt`, `ui/components/Cards.kt`, and the Collection, NowPlaying, Browse and Home screens wherever `CoverArt(color, …)` shows a track, album or video

**Interfaces:**
- Produces:
  - `class ArtworkLoader(context: Context, maxBytes: Int = 32 * 1024 * 1024) { suspend fun load(uri: String, sizePx: Int): ImageBitmap? }`
  - `@Composable fun rememberArtwork(uri: String?, sizePx: Int): ImageBitmap?`
  - `CoverArt` gains `artworkUri: String? = null`. When the bitmap loads it draws it with `ContentScale.Crop`; otherwise it draws the generated art as today.
  - Track and video thumbnail URI: the item's own `uri`. An album's artwork is its first track's `uri`. On API 26–28 the album fallback is `content://media/external/audio/albumart/<albumId>`.
  - `MediaCollection` gains `artworkUri: String? = null`, which `MediaIndex.build` fills in.

- [ ] **Step 1:** Implement the loader:
  - API 29+: `resolver.loadThumbnail(Uri.parse(uri), Size(sizePx, sizePx), null)`.
  - API 26–28, audio: `openInputStream` on the album-art URI. Video: `MediaStore.Video.Thumbnails.getThumbnail(resolver, id, MINI_KIND, null)`.
  - The demo video (`android.resource` uri): `MediaMetadataRetriever().setDataSource(context, uri)`, then `getScaledFrameAtTime` (API 27+) or `getFrameAtTime`. The demo song has no embedded cover, so it returns null.
  - Catch `IOException`, `FileNotFoundException`, `SecurityException` and `IllegalArgumentException`, and return null.
  - Cache with an `LruCache<String, ImageBitmap>` whose size is the bitmap byte count, keyed by `"$uri@$sizePx"`.
- [ ] **Step 2:** Check on the emulator. Expected: tagged albums show the orange embedded cover, untagged tracks show generated art, video rows show frames, and fast scrolling through Browse → Songs doesn't stutter.
- [ ] **Step 3:** Docs: ARCHITECTURE decision D6, CODEBASE row. Commit with `feat: load embedded artwork and video thumbnails`.

## Milestone B: Play it everywhere

### Task 8: PlaybackService and a MediaController-backed PlayerViewModel

**Files:**
- Create: `playback/PlaybackService.kt`, `playback/MediaItems.kt`, `playback/PlaybackPolicies.kt` (`ErrorPolicy` only here), `playback/SessionCommands.kt`,
  `playback/VideoQueue.kt`, `playback/QueueShuffleOrder.kt`, `test/.../playback/VideoQueueActionTest.kt`, `test/.../playback/QueueShuffleOrderTest.kt`,
  `test/.../playback/PlayerStateMappingTest.kt`, `test/.../playback/ErrorPolicyTest.kt`
- Modify: `AndroidManifest.xml`, `player/PlayerViewModel.kt`, `MusifyApp.kt`

**Interfaces:**
- Produces:
  - `fun Track.toMediaItem(): MediaItem`:
    - `mediaId = id`, `uri = uri`
    - metadata `title`, `artist = artistNames`, `albumTitle`, `artworkUri` (the track's own uri, so the notification gets artwork)
    - `mediaType = MEDIA_TYPE_MUSIC` (`MEDIA_TYPE_VIDEO` for `isVideo`)
  - `data class PlayerSnapshot(val mediaIds: List<String>, val titles: List<String>, val artists: List<String>, val currentIndex: Int, val upNextIndices: List<Int>, val isPlaying: Boolean, val positionMs: Long, val durationMs: Long, val shuffle: Boolean, val repeat: RepeatMode, val speed: Float)`
  - `fun PlayerSnapshot.toState(previous: PlayerState, resolve: (String) -> Track?): PlayerState`.
    Unknown ids become a minimal `Track(id, title, artistIds = emptyList(), artistNames = artist, collectionId = "", color = paletteColor(id), durationMs = 0)`.
  - `PlayerState` gains `speed: Float = 1f`, `lastError: String? = null`, `sleepEndsAtMs: Long? = null` (Task 12), and `contextId: String? = null`.
  - `sealed interface ErrorAction { data object SkipToNext : ErrorAction; data object Stop : ErrorAction }`
  - `object ErrorPolicy { fun onError(consecutiveErrors: Int, hasNext: Boolean): ErrorAction }`, which skips while `hasNext && consecutiveErrors < 3`
  - The mixed queue (D7):
    - `sealed interface VideoQueueAction { data object StartNew : VideoQueueAction; data object OpenCurrent : VideoQueueAction; data object InsertNext : VideoQueueAction; data class MoveNext(val fromIndex: Int) : VideoQueueAction }`
    - `fun videoQueueAction(queueIds: List<String>, currentIndex: Int, upNextIndices: List<Int>, videoId: String): VideoQueueAction`. A copy that has already played doesn't count as coming up.
    - `class QueueShuffleOrder(currentIndex: () -> Int, random: Random = Random.Default) : ShuffleOrder`, with `fun startingAt(index: Int): QueueShuffleOrder` (a new random order with `index` first, so shuffling plays every item once). Its `cloneAndInsert(insertionIndex, count)`:
      - into an empty order: random
      - at `currentIndex() + 1`: right after the current item in play order
      - anywhere else: at the end of the play order
      - One known limit: when the current item is the last one in the unshuffled queue, "Add to queue" lands at that same index, so it plays next instead of last.
  - `class PlaybackService : MediaSessionService()`:
    - ExoPlayer with music `AudioAttributes`, `handleAudioFocus = true`, `setHandleAudioBecomingNoisy(true)`
    - A session whose `setSessionActivity` is a `PendingIntent` to `MainActivity` (`FLAG_IMMUTABLE`)
    - The video track is **off** by default: `trackSelectionParameters` has `setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)`. Only the video player screen turns it on (Task 14), so a video that plays behind the mini player or in the background costs no video decoding.
    - `setShuffleOrder(QueueShuffleOrder { player.currentMediaItemIndex })`, replaced by `startingAt(currentMediaItemIndex)` each time `onShuffleModeEnabledChanged(true)` fires
    - The default `onTaskRemoved` behaviour (keep running while playing)
    - On `onPlayerError`, apply `ErrorPolicy`: `seekToNextMediaItem(); prepare(); play()`, or `stop()`
    - `onDestroy` releases the session and player
  - `class PlayerViewModel`:
    - It builds `MediaController` from `SessionToken(app, ComponentName(app, PlaybackService::class.java))` with `buildAsync()`.
    - `val player: StateFlow<Player?>` exposes the controller, which the video surface needs.
    - `var resolve: (String) -> Track?` is set by `MusifyApp` in a `SideEffect`.
    - `play(tracks, startIndex, contextLabel, contextTitle, shuffle, contextId: String? = null)`
    - `play(..., shuffle = true)` turns shuffle off, sets the items, then turns it on, so the service always builds a fresh order for the new queue.
    - `playVideo(video: Video, startPositionMs: Long)` applies `videoQueueAction(...)`:
      - `StartNew`: `setMediaItems` with the one video, context "Playing from videos" / the folder's name / `f:<folder>`
      - `OpenCurrent`: only `play()`
      - `InsertNext`: `addMediaItem(currentMediaItemIndex + 1, item)`, then `seekTo(currentMediaItemIndex + 1, startPositionMs)`. The context stays.
      - `MoveNext(from)`: `removeMediaItem(from)`, then the same as `InsertNext`, reading `currentMediaItemIndex` again after the removal
      - All of them call `prepare()` if the player is idle, then `play()`.
    - The existing commands stay, now calling the controller.
    - `fun consumeError()`
    - The 500 ms position ticker stays.
    - It releases the controller in `onCleared` (`MediaController.releaseFuture`).
  - Remove `demoUri`. Every item plays its own `uri`, and only `DemoMedia` points at `res/raw`.
- Manifest:
  ```xml
  <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
  <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
  <service android:name=".playback.PlaybackService" android:exported="true" android:foregroundServiceType="mediaPlayback">
      <intent-filter><action android:name="androidx.media3.session.MediaSessionService" /></intent-filter>
  </service>
  ```

- [ ] **Step 1: Write the failing tests:**
  `ErrorPolicyTest` (`firstError_withNext_skips`, `thirdConsecutiveError_stops`, `lastItem_stops`),
  `PlayerStateMappingTest` (`emptySnapshot_hasNoCurrent`, `currentResolvedFromRepository`,
  `unknownId_fallsBackToMetadataTitle`, `upNext_followsSnapshotOrder`, `repeatAndShuffleCopied`),
  `VideoQueueActionTest` (`emptyQueue_startsNew`, `currentVideo_opensIt`, `videoComingUp_movesNext`, `videoAlreadyPlayed_insertsAgain`, `otherwise_insertsNext`),
  `QueueShuffleOrderTest` (`insertAfterCurrent_playsNext`, `insertAtEnd_playsLast`, `startingAt_visitsEveryItemOnce`, `remove_keepsOrderOfTheRest`).
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Implement the service, controller connection and manifest entries.
  - The **service** counts consecutive errors in its `Player.Listener.onPlayerError`, resets the count when `onPlaybackStateChanged` reaches `STATE_READY`, and applies `ErrorPolicy`.
  - The **view model** listens to `onPlayerError` on the controller (errors are forwarded to controllers) and sets `lastError = "Couldn't play <title>"`. `MusifyApp` shows it as a `Snackbar`, then calls `consumeError()`.
- [ ] **Step 4:** Check on the emulator:
  - Play `Album One`, press Home, and lock the screen. Expected: audio continues, and the notification shows the title, artwork and play/pause/next/previous controls.
  - Expected: `adb shell dumpsys activity services com.example.musify` lists `PlaybackService` as `isForeground=true`.
  - The Android 17 background-audio check is put off (D12, B-53). The service is still built to those rules.
  - Queue `corrupt.mp3` between two good tracks. Expected: it is skipped with a snackbar.
  - Play `Album One` with shuffle on, then call `playVideo` for `landscape.mp4` from Home's "Recent videos" (temporarily wired in debug). Expected: the video's sound starts at once, and all remaining album tracks play after it.
- [ ] **Step 5:** Docs: ARCHITECTURE §2 (`PlaybackService`, the controller, decision rows), FEATURES (background playback), CODEBASE (`playback/`). Commit with `feat: play through a MediaSessionService for background playback and notification`.

### Task 9: User data: likes, play counts, recents

**Files:**
- Create: `userdata/UserDataOps.kt`, `userdata/UserDataRepository.kt`, `test/.../userdata/UserDataOpsTest.kt`, `test/.../userdata/UserDataSerializerTest.kt`
- Modify: `userdata/UserData.kt`, `AppContainer.kt`, `playback/PlaybackService.kt`, `playback/PlaybackPolicies.kt`, `player/PlayerViewModel.kt`, `MusifyApp.kt`

**Interfaces:**
- Produces:
  - Models:
    ```kotlin
    @Serializable data class UserData(
        val likedTrackIds: List<String> = emptyList(),          // newest first
        val playlists: List<StoredPlaylist> = emptyList(),
        val playCounts: Map<String, Int> = emptyMap(),
        val recentCollectionIds: List<String> = emptyList(),    // newest first, max 20
        val savedIds: List<String> = emptyList(),               // saved albums, playlists, followed artists; newest first
        val videoPositions: Map<String, Long> = emptyMap(),
        val lastSession: StoredSession? = null,
    )
    @Serializable data class StoredPlaylist(val id: String, val name: String, val trackIds: List<String>, val createdAtMs: Long)   // trackIds may hold video ids ("v…")
    @Serializable data class StoredItem(val id: String, val uri: String, val title: String, val artist: String, val isVideo: Boolean)
    @Serializable data class StoredSession(val items: List<StoredItem>, val index: Int, val positionMs: Long, val contextLabel: String, val contextTitle: String, val contextId: String?, val shuffle: Boolean, val repeat: RepeatMode)
    ```
    `RepeatMode` becomes `@Serializable`.
  - Reducers in `UserDataOps.kt`, all `UserData.() -> UserData` extensions:
    - `toggleLike(trackId)`
    - `toggleSaved(id)`: the heart on albums and playlists, and Follow on artists. Saved items show the pin and come first in Your Library.
    - `recordPlay(trackId)`
    - `recordCollection(id)`: moves the id to the front, removes duplicates, keeps 20
    - `saveVideoPosition(videoId, positionMs, durationMs)`: removes the entry when `positionMs < 5_000` or `positionMs > durationMs * 0.95`
    - `forget(id: String)`: removes a song or video from likes, playlists, play counts and video positions. It is called only after the user deletes that file in Musify (Task 18).
  - Play counting in `PlaybackPolicies.kt`:
    - `class PlayTimeTracker(clock: () -> Long) { fun onPlaying(); fun onPaused(); fun takePlayedMs(): Long }`
    - `fun countsAsPlay(playedMs: Long, durationMs: Long): Boolean = playedMs >= minOf(30_000, durationMs / 2)`
  - `class UserDataRepository(store: DataStore<UserData>, scope: CoroutineScope) { val data: StateFlow<UserData>; fun update(op: UserData.() -> UserData) }`
    - `UserDataSerializer` uses `Json { ignoreUnknownKeys = true }`.
    - Corrupt data is handled with `ReplaceFileCorruptionHandler { UserData() }`.
    - The file is `userdata.json`.
  - The service records plays on `onMediaItemTransition` and `onPlaybackStateChanged(STATE_ENDED)`, writing through `AppContainer.userData`. Videos aren't counted, so they don't affect top artists.
  - The service also saves video positions, so they are right however the video was playing (full screen, PiP or sound only): every 5 s while a video plays, on pause, and in `onPositionDiscontinuity` from `oldPosition` when the queue leaves a video.
  - `PlayerViewModel.play(...)` records `contextId` with `recordCollection`. `toggleLike` writes to `UserData`, and `PlayerState.likedTrackIds` comes from `UserData`.
  - Nothing in `UserData` is erased because a scan didn't find it. `LocalMusicRepository` skips ids it can't resolve, so items come back when their folder, card or permission does.

- [ ] **Step 1: Write the failing tests:**
  - `UserDataOpsTest`: `toggleLike_addsToFrontThenRemoves`, `recordCollection_movesToFront_dedupes_caps20`,
    `recordPlay_increments`, `saveVideoPosition_nearStartOrEnd_clears`, `saveVideoPosition_middle_stores`,
    `forget_removesIdEverywhere`, `forget_unknownId_noChange`, `toggleSaved_addsAndRemoves`.
  - `PlayTimeTrackerTest`: `accumulatesOnlyWhilePlaying`, `countsAsPlay_shortTrack_halfIsEnough`, `countsAsPlay_longTrack_30s`.
  - `UserDataSerializerTest`: `roundTrip`, `unknownKeys_ignored`, `garbage_throwsCorruptionException`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Check on the emulator. Like a track, kill the app (`adb shell am force-stop com.example.musify`) and relaunch. Expected: it is still liked, it appears in Liked Songs, and "Recently played" shows the album. Save an album and follow an artist. Expected: both are still saved after a relaunch, pinned at the top of Your Library.
- [ ] **Step 4:** Docs. Commit with `feat: persist likes, play counts and history with DataStore`.

### Task 10: Playlists and the track options sheet

**Files:**
- Create: `ui/components/TrackOptionsSheet.kt`, `ui/components/PlaylistDialogs.kt`
- Modify: `userdata/UserDataOps.kt` (+tests), `ui/screens/collection/CollectionScreen.kt`, `ui/screens/library/LibraryScreen.kt`, `MusifyApp.kt`, every screen that shows `TrackRow` with `onMore`

**Interfaces:**
- Produces:
  - Reducers:
    - `createPlaylist(name: String, nowMs: Long): Pair<UserData, String>`: the new id is `"p$nowMs"`; the name is trimmed, and blank becomes `"My playlist #N"`
    - `renamePlaylist(id, name)`
    - `deletePlaylist(id)`
    - `addToPlaylist(id, trackIds)`: skips ids already present and returns the number added
    - `removeFromPlaylist(id, position)`
    - `movePlaylistItem(id, from, to)`
  - `data class TrackOptions(val track: Track, val inPlaylistId: String? = null, val position: Int? = null)`
  - `@Composable fun CollectionOptionsSheet(title: String, subtitle: String, color: Color, artworkUri: String?, onDismiss: () -> Unit, onPlayNext: () -> Unit, onAddToQueue: () -> Unit, onAddToPlaylist: () -> Unit, onRename: (() -> Unit)?, onDelete: (() -> Unit)?)`.
    The **⋯** on every album, playlist, folder and artist page opens it. The actions apply to all of its songs. Rename and Delete show only for user playlists. Same file as the track sheet.
  - A playlist can hold songs and videos. `TrackRow` shows `Icons.Rounded.Videocam` before the subtitle of a video.
  - `@Composable fun TrackOptionsSheet(options: TrackOptions, canDelete: Boolean, onDismiss: () -> Unit, onPlayNext: () -> Unit, onAddToQueue: () -> Unit, onAddToPlaylist: () -> Unit, onRemoveFromPlaylist: (() -> Unit)?, onGoToAlbum: () -> Unit, onGoToArtist: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit)`
    - It is a `ModalBottomSheet` with the track header (art, title, artist) and one row per action.
    - Play next / Add to queue come from Task 11 and are hidden until then. Share and Delete come from Task 18.
  - `CollectionScreen` for user playlists has drag-to-reorder rows.
    Use a long-press drag on the `DragHandle`, implemented with `Modifier.pointerInput` + `detectDragGesturesAfterLongPress` and a `LazyListState` item offset.
  - Library's **+** appears and opens the create dialog, then the new playlist.

- [ ] **Step 1: Write the failing tests:**
  `createPlaylist_blankName_numbered`, `addToPlaylist_skipsDuplicates_returnsAddedCount`,
  `movePlaylistItem_movesDown_and_up`, `removeFromPlaylist_outOfRange_noChange`,
  `deletePlaylist_alsoRemovesFromRecentsAndSaved`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Build the sheet and dialogs, and route every `TrackRow.onMore` to the sheet. This replaces the Collection screen's current behaviour of opening the artist from `…`.
- [ ] **Step 4:** Check on the emulator: create "Road", add 3 songs from three different screens and one video, reorder, rename, then kill and relaunch. Expected: the order and name persist.
- [ ] **Step 5:** Docs: FEATURES gets a playlists section and the "Not implemented yet" table shrinks. Commit with `feat: create and edit playlists from a track options sheet`.

### Task 11: Queue editing and session restore

**Files:**
- Create: `test/.../playback/SessionRestoreTest.kt`
- Modify: `player/PlayerViewModel.kt`, `playback/PlaybackService.kt`, `playback/MediaItems.kt`, `ui/screens/player/QueueScreen.kt`, `AndroidManifest.xml`

**Interfaces:**
- Produces:
  - `PlayerViewModel` methods:
    - `playNext(tracks: List<Track>)`: inserts at `currentMediaItemIndex + 1`. Videos are passed as `video.asTrack()`.
    - `addToQueue(tracks: List<Track>)`
    - `removeFromQueue(mediaIndex: Int)`
    - `moveInQueue(from: Int, to: Int)`: only allowed when `!shuffle`; the UI hides drag handles while shuffled
  - `PlayerState` gains `upNextMediaIndices: List<Int>`, so the UI can address items.
  - `fun StoredSession.toRestorable(exists: (String) -> Boolean): Pair<List<StoredItem>, Int>?`:
    - drops items that no longer exist
    - moves the index to the nearest surviving item
    - returns null when nothing survives
  - The service saves `lastSession` (and `MediaItem` ↔ `StoredItem`) on `onMediaItemTransition`, on pause, and in `onTaskRemoved`/`onDestroy`.
  - `MediaSession.Callback.onPlaybackResumption(...)` returns `MediaItemsWithStartPosition` from `lastSession`.
  - Manifest: `androidx.media3.session.MediaButtonReceiver` (exported, `android.intent.action.MEDIA_BUTTON`). Per the docs, declaring it requires implementing `onPlaybackResumption`.
  - On first controller connection with an empty timeline, `PlayerViewModel` restores `lastSession` **paused** (`setMediaItems`, `seekTo`, `prepare()` without `play()`).

- [ ] **Step 1: Write the failing tests:** `allItemsExist_keepsIndex`, `currentRemoved_movesToNextSurvivor`, `currentAndAfterRemoved_movesToPreviousSurvivor`, `noneExist_returnsNull`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Queue UI:
  - Songs and videos share the list. A video row shows its 16:9 frame, its length and the video badge.
  - Row keys use the media index with the id (`"$mediaIndex-$id"`). Today's key is the id alone, which crashes the list when the same item is queued twice.
  - `skipTo(track)` becomes `skipToIndex(mediaIndex: Int)` for the same reason.
  - Swipe a row to remove it (`SwipeToDismissBox`) and drag to reorder (reuse Task 10's drag modifier).
  - Header actions: **Clear queue** and **Save as playlist** (`createPlaylist` + `addToPlaylist`).
  - The track options sheet now shows Play next and Add to queue.
- [ ] **Step 4:** Check on the emulator:
  - Play next on a song, reorder, and remove. Expected: the notification's next track matches.
  - Queue a song, a video, then the same song again. Expected: the Queue screen shows all three, each row can be tapped or removed on its own, and they play in order.
  - Force-stop and relaunch. Expected: the mini player shows the last track paused at the saved position.
  - Run `adb shell input keyevent KEYCODE_MEDIA_PLAY` with the app killed. Expected: playback resumes.
- [ ] **Step 5:** Docs. Commit with `feat: edit the queue and restore the last session`.

### Task 12: Sleep timer, playback speed and equalizer

**Files:**
- Modify: `playback/PlaybackPolicies.kt` (+`SleepTimerTest`), `playback/SessionCommands.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`, `ui/screens/player/NowPlayingScreen.kt`, `AndroidManifest.xml`

**Interfaces:**
- Produces:
  - `sealed interface SleepOption { data class Minutes(val value: Int) : SleepOption; data object EndOfTrack : SleepOption; data object Off : SleepOption }`
  - `fun sleepEndsAt(nowMs: Long, option: SleepOption): Long?`, where `EndOfTrack` returns `-1L`, meaning "at the item end"
  - Custom command `SessionCommands.SLEEP = SessionCommand("musify.SLEEP", Bundle.EMPTY)` with argument keys `"minutes"` (Int; `-1` = end of track, `0` = off).
  - The service's handling:
    - It schedules a coroutine in `lifecycleScope`. `MediaSessionService` is a `LifecycleService` since Media3 1.10.
    - `EndOfTrack` uses `player.pauseAtEndOfMediaItems = true`, which is reset after it fires.
    - It publishes `session.setSessionExtras(bundleOf("sleepEndsAtMs" to …, "audioSessionId" to player.audioSessionId))`.
    - It accepts the command in `onConnect` only for its own package (Media3 1.11 grants untrusted controllers read-only access by default).
  - Equalizer:
    - The service broadcasts `AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION` / `ACTION_CLOSE_...` with the audio session id and package.
    - The UI launches `ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL` with `EXTRA_AUDIO_SESSION` and `EXTRA_CONTENT_TYPE = CONTENT_TYPE_MUSIC`.
    - The row is shown only if `packageManager.queryIntentActivities` returns a match.
    - Add `<queries><intent><action android:name="android.media.action.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL" /></intent></queries>`.
  - `PlayerViewModel.setSleepTimer(option: SleepOption)`, `setSpeed(speed: Float)` (choices 0.5, 0.75, 1.0, 1.25, 1.5, 2.0).
  - Now Playing's **⋯** opens a sheet with: Sleep timer (with remaining time when on), Playback speed, Equalizer, and the track options.
    The **Connect to a device** and **Share** icons are removed from Now Playing and the mini player; Share lives in the track options from Task 18.

- [ ] **Step 1: Write the failing tests:** `minutes_addsToNow`, `off_isNull`, `endOfTrack_isMarker`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Check on the emulator:
  - Set the sleep timer to 1 min (temporarily allow `Minutes(1)` in debug). Expected: playback pauses after about 60 s with the app in the background.
  - Choose End of track. Expected: playback pauses at the track end.
  - Set the speed to 1.5×. Expected: it persists across tracks within the session.
- [ ] **Step 4:** Docs. Commit with `feat: sleep timer, playback speed and system equalizer`.

## Milestone C: Video, including in the background

### Task 13: Videos tab

**Files:**
- Create: `ui/screens/videos/VideosScreen.kt`
- Modify: `navigation/Navigator.kt` (`Tab.Videos(Route.Videos)` between Search and Library; `Route.Video` renamed to `Route.VideoPlayer`, still a `data object` in `isFullScreen`, because the player always shows the queue's current item), `ui/components/Shell.kt` (4 tabs, `Icons.Outlined.VideoLibrary` / `Icons.Filled.VideoLibrary`, label "Videos"), `MusifyApp.kt`

**Interfaces:**
- Produces: `@Composable fun VideosScreen(videos: List<Video>, positions: Map<String, Long>, access: MediaAccess, onPlay: (Video) -> Unit, onManageAccess: () -> Unit, onVideoOptions: (Video) -> Unit)`
  - A `TabHeader("Videos")` with folder chips: All, plus one per folder that has videos.
  - Sort: Date added / Name / Duration / Size. Grid (2 columns, 16:9 thumbnails) or list.
  - Thumbnails show a duration badge and an accent progress line at `positions[id] / durationMs`.
  - `PartialVideo` shows a banner: "You've given access to some videos only." with **Manage**, which re-requests `READ_MEDIA_VISUAL_USER_SELECTED`.
  - `onPlay` pushes `Route.VideoPlayer`, which still shows the old demo player until Task 14.
  - `onVideoOptions` opens the options sheet from Task 10: Play next, Add to queue, Add to playlist.

- [ ] **Step 1:** Build the screen and navigation, with a `@Preview` from `PreviewData.index.videos`.
- [ ] **Step 2:** Check on the emulator. Expected: 4 test videos are listed (the corrupt one may be missing) with frames and durations, and the folder chip `Movies/MusifyTest/` filters them.
- [ ] **Step 3:** Docs. Commit with `feat: videos tab with folders, sorting and resume progress`.

### Task 14: Video player on the session player

**Files:**
- Create: `ui/screens/video/VideoPlayerScreen.kt`, `test/.../video/TrackLabelTest.kt`, `test/.../navigation/PlayerRouteTest.kt`
- Delete: `ui/screens/video/VideoScreen.kt`
- Modify: `MusifyApp.kt`, `navigation/Navigator.kt` (`playerRouteFor`), `MainActivity.kt` (`configChanges` adds `smallestScreenSize|uiMode`)

**Interfaces:**
- Consumes: `PlayerViewModel.player: StateFlow<Player?>` and `playVideo` (Task 8), `videoPositions` (Task 9), the options sheet and playlist picker (Task 10).
- Produces:
  - `@Composable fun VideoPlayerScreen(player: Player?, state: PlayerState, moreFromFolder: List<Video>, settings: Settings, onBack: () -> Unit, onPlayVideo: (Video) -> Unit, onOpenQueue: () -> Unit, onAddToPlaylist: (Track) -> Unit, onVideoOptions: (Video) -> Unit)`. It shows `state.current`.
  - Wiring: every `onPlayVideo` and `onPlay` for a video calls `playerViewModel.playVideo(video, if (settings.resumeVideos) positions[id] ?: 0 else 0)`, then pushes `Route.VideoPlayer`. A video the queue reaches on its own starts from the beginning.
  - `fun playerRouteFor(top: Route, current: Track?, inPip: Boolean): Route?`, applied with `navigator.replace(...)` whenever the current item changes or PiP ends:
    - `VideoPlayer` on top and the current item is a song → `NowPlaying`
    - `NowPlaying` or `Lyrics` on top and the current item is a video → `VideoPlayer`
    - anything else, or in PiP → null (stay)
  - The screen turns the video track on at `ON_START` and off when it leaves the composition.
  - While the current item is a song in PiP, the PiP window shows its cover art.
  - `fun trackLabel(language: String?, label: String?, channelCount: Int, ordinal: Int): String`:
    - the label if it isn't blank
    - otherwise the language's display name (`Locale.forLanguageTag(lang).displayLanguage`) plus " · Stereo" or " · 5.1" for 2 or 6 channels
    - otherwise "Track N"
  - Surface: `AndroidView(PlayerView)` with `useController = false` and `player = controller`. `PlayerView` accepts a `MediaController`.
  - Controls, which keep today's overlay layout and auto-hide after 3 s:
    - ±10 s buttons, play/pause, time and seek bar, mute
    - **Speed**, **Audio & subtitles** (from `player.currentTracks`, applied with `TrackSelectionOverride` via `trackSelectionParameters`; "Off" for text)
    - **Resize**: Fit / Fill / Zoom, using `PlayerView.resizeMode` `FIT` / `FILL` / `ZOOM`
    - **Fullscreen**: toggles `requestedOrientation` between `SENSOR_LANDSCAPE` and `UNSPECIFIED` and hides the system bars with `WindowInsetsControllerCompat`. Both are put back on dispose, including when the queue moves on to a song. It is ignored on tablets at sw ≥ 600dp per Android 16+, so the layout must handle any orientation.
  - Gestures on the video area:
    - double-tap left or right: -10 s / +10 s
    - vertical drag on the left half: window brightness (`window.attributes.screenBrightness`, reset on dispose)
    - vertical drag on the right half: music stream volume (`AudioManager.setStreamVolume`)
  - Below the player in portrait: the title, **Add to playlist** and (from Task 18) **Share** pills, a queue button, "Next in queue" (one row, if there is one), then "More from this folder". Tapping a video there plays it by the D7 rules.
  - Predictive back: use `BackHandler`. `onBackPressed` isn't called at targetSdk 36+. In fullscreen, Back exits fullscreen first.

- [ ] **Step 1: Write the failing tests:** `label_preferred`, `languageAndStereo`, `languageAnd51`, `noInfo_numbered`; `PlayerRouteTest`: `videoPlayer_songStarts_goesToNowPlaying`, `nowPlaying_videoStarts_goesToVideoPlayer`, `lyrics_videoStarts_goesToVideoPlayer`, `queueScreen_stays`, `otherScreens_stay`, `inPip_stays`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Build the screen.
- [ ] **Step 4:** Check on the emulator with `two-tracks.mkv`:
  - Switch the audio to Spanish. Expected: the 550 Hz tone plays.
  - Turn on English subtitles. Expected: both cues appear.
  - Expected: Fullscreen rotates, and the gestures work.
  - Leave at 0:20 and reopen. Expected: playback resumes at about 0:20.
  - Play `corrupt.mp4` with nothing else queued. Expected: a snackbar, and the screen stays put.
  - Play a song, then tap `landscape.mp4`. Expected: the video starts, and when it ends the screen changes to Now Playing with the next song.
  - Queue a video after a song and wait on Now Playing. Expected: the video player opens by itself when the video starts. Wait on Home instead. Expected: Home stays, and the mini player shows the video badge.
- [ ] **Step 5:** Docs. Commit with `feat: video player on the shared session with tracks, speed, resize and gestures`.

### Task 15: Background video playback

**Files:**
- Create: `test/.../video/BackgroundActionTest.kt`
- Modify: `ui/screens/video/VideoPlayerScreen.kt`, `MusifyApp.kt` (the mini player for video items), `ui/components/Shell.kt`

**Interfaces:**
- Produces:
  - `enum class BackgroundAction { None, Pause, AudioOnly }`
  - `fun backgroundAction(mode: BackgroundVideoMode, isPlaying: Boolean, inPip: Boolean, pipSupported: Boolean): BackgroundAction`:
    - not playing, or in PiP → `None`
    - `Pause` → `Pause`
    - `PlayAudio` → `AudioOnly`
    - `PictureInPicture`, PiP not supported → `AudioOnly` (decision D3)
    - `PictureInPicture`, supported but not in PiP → `AudioOnly` (the user dismissed or declined PiP)
  - In `VideoPlayerScreen`, a `LifecycleEventObserver`:
    - `ON_STOP` applies the action. `AudioOnly` sets `player.trackSelectionParameters = …buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()` and clears the `PlayerView`'s player. `Pause` pauses.
    - `ON_START` re-enables the video track and reattaches the surface.
    - The observer lives in `VideoPlayerScreen`, so a queue that reaches a video while the app is in the background just plays its sound (D9). When the user comes back, `playerRouteFor` opens the right screen.
  - Back from the video player follows decision D8: `PlayAudio` keeps playing, the others pause.
  - The mini player for an `isVideo` item shows a small `Icons.Rounded.Videocam` badge, and tapping it pushes `Route.VideoPlayer` instead of Now Playing.

- [ ] **Step 1: Write the failing tests:** one test per row of the rules above, plus `notPlaying_none` and `inPip_none`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Check on the emulator with the mode set to "Keep playing audio" (Settings comes in Task 17; temporarily default to `PlayAudio`):
  - Play `landscape.mp4` and press Home. Expected: the audio continues, and the notification shows the video title, a thumbnail and controls.
  - Lock the screen. Expected: it continues.
  - Expected: `adb shell dumpsys media_session` shows the session with `state=PLAYING`, and a temporary debug log in the `ON_STOP` handler prints `currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO) == false` (remove the log afterwards).
  - Return to the app. Expected: the video picks up at the current audio position with no seek.
  - Set mode `Pause` and press Home. Expected: it pauses.
  - Still in mode `Pause`: queue a video after a short song, play the song and lock the screen. Expected: the video's sound plays after the song.
- [ ] **Step 4:** Docs: FEATURES (background video), ARCHITECTURE (how background video works, key decision). Commit with `feat: keep video audio playing in the background`.

### Task 16: Picture-in-picture

**Files:**
- Create: `ui/pip/Pip.kt`, `test/.../pip/PipAspectTest.kt`
- Modify: `MainActivity.kt`, `AndroidManifest.xml` (`android:supportsPictureInPicture="true"`, `android:launchMode="singleTask"`), `ui/screens/video/VideoPlayerScreen.kt`, `MusifyApp.kt`

**Interfaces:**
- Produces:
  - `fun pipAspect(width: Int, height: Int): Pair<Int, Int>`:
    - clamps the ratio to between 100:239 and 239:100, the platform limits
    - zero or negative sizes return `16 to 9`
  - `interface PipHost { val supported: Boolean; fun update(enabled: Boolean, aspect: Pair<Int, Int>, sourceRect: android.graphics.Rect?) }` and `val LocalPipHost = staticCompositionLocalOf<PipHost?> { null }`
    - `MainActivity` implements it.
    - `supported = packageManager.hasSystemFeature(FEATURE_PICTURE_IN_PICTURE)`.
    - `update` calls `setPictureInPictureParams(PictureInPictureParams.Builder().setAspectRatio(Rational).setSourceRectHint(rect).apply { if (SDK >= 31) { setAutoEnterEnabled(enabled); setSeamlessResizeEnabled(true) } }.build())`.
    - On API 26–30, `onUserLeaveHint()` calls `enterPictureInPictureMode(params)` when `enabled`.
  - `@Composable fun rememberIsInPipMode(): Boolean`. It reads `isInPictureInPictureMode` and listens with `addOnPictureInPictureModeChangedListener`, as on the Compose PiP page.
  - `VideoPlayerScreen`:
    - It calls `update(enabled = mode == PictureInPicture && isPlaying && isVideo, ...)` whenever those change, with the `PlayerView`'s bounds from `onGloballyPositioned` → `boundsInWindow()`.
    - It calls `update(enabled = false)` on dispose.
    - In PiP it draws only the surface: no controls, no shell, no lists.
  - `MusifyApp` hides the shell when PiP is on, and passes `inPip` to `playerRouteFor`.
  - The media session supplies PiP's play/pause/next/previous buttons automatically.

- [ ] **Step 1: Write the failing tests:** `landscape_kept`, `ultraWide_clampedTo239_100`, `ultraTall_clampedTo100_239`, `zero_defaults16x9`.
- [ ] **Step 2:** Run them. Expected: FAIL. Implement, then run them. Expected: PASS.
- [ ] **Step 3:** Check on the emulator (mode PictureInPicture):
  - Play `landscape.mp4` and press Home. Expected: a PiP window appears with play/pause.
  - Play `portrait.mp4`. Expected: a tall PiP window.
  - Tap PiP to expand. Expected: back to the full player.
  - Close PiP with its X. Expected: the activity stops, and per `backgroundAction` the audio continues (`AudioOnly`).
  - Queue a song after the video and let the video end in PiP. Expected: the PiP window shows the song's cover, and expanding it opens Now Playing.
  - Pause the video, then press Home. Expected: no PiP (auto-enter is disabled while paused).
- [ ] **Step 4:** Docs. Commit with `feat: picture-in-picture for videos`.

## Milestone D: Surrounding features

### Task 17: Settings screen (replaces Profile)

**Files:**
- Create: `ui/screens/settings/SettingsScreen.kt`
- Delete: `ui/screens/profile/ProfileScreen.kt`
- Modify: `navigation/Navigator.kt` (`Route.Profile` → `Route.Settings`), `ui/components/TopBars.kt` (the header avatar becomes a settings icon button, `Icons.Outlined.Settings`, "Settings"), `MusifyApp.kt`

**Interfaces:**
- Produces: `@Composable fun SettingsScreen(settings: Settings, folders: List<String>, scanning: Boolean, trackCount: Int, videoCount: Int, equalizerAvailable: Boolean, onUpdate: ((Settings) -> Settings) -> Unit, onRescan: () -> Unit, onOpenEqualizer: () -> Unit, onBack: () -> Unit)`. Sections and rows, reusing `SettingRow` from today's Profile:
  - **Library:** "N songs · M videos". **Rescan** (with a spinner while `scanning`). **Hide short audio**: Off / 30 s / 60 s. **Folders**: a checklist; unchecking a folder adds it to `excludedFolders`. `Demo` is in the list like the others, so this is also how to hide the demo song and video.
  - **Playback:** Equalizer (if available).
  - **Videos:** **When you leave a playing video**: Pause / Keep playing audio / Picture-in-picture (PiP is disabled with "Not supported on this device" if `!supported`). **Resume videos where you left off** (switch).
  - **About:** "Musify <versionName>" from `packageManager.getPackageInfo`.
- [ ] **Step 1:** Build the screen, then check on the emulator: change each setting, kill and relaunch. Expected: the values persist. Expected: unchecking `Music/MusifyTest/` empties Songs, and re-checking restores it.
- [ ] **Step 2:** Docs: FEATURES ("Profile and settings" becomes "Settings"). Commit with `feat: settings for library, playback and background video`.

### Task 18: Share and delete

**Files:**
- Modify: `ui/components/TrackOptionsSheet.kt`, `MusifyApp.kt`, `ui/screens/videos/VideosScreen.kt` (video options: Share, Delete, Play audio only)

**Interfaces:**
- Produces:
  - Neither action is shown for demo items (`DemoMedia.isDemo`), because they live inside the app.
  - **Share:** `Intent(ACTION_SEND).setType(mimeType ?: "audio/*" or "video/*").putExtra(EXTRA_STREAM, uri).addFlags(FLAG_GRANT_READ_URI_PERMISSION)`, wrapped in `Intent.createChooser`.
  - **Delete** (API 30+ only; hidden below, `canDelete = SDK_INT >= 30`):
    - `MediaStore.createDeleteRequest(resolver, listOf(uri))` launched with `rememberLauncherForActivityResult(StartIntentSenderForResult())`.
    - On `RESULT_OK`, remove the item from the queue if it's there. The library refreshes through its `ContentObserver`, and `forget(id)` cleans up the user data.
  - **Play audio only** (videos): `playVideo` + `BackgroundAction.AudioOnly` applied right away; the mini player shows it.
- [ ] **Step 1:** Implement, then check on the emulator. Expected: Share opens the chooser. Expected: deleting `untagged-file` shows the system dialog, and on confirm the file disappears from Songs and from any playlist.
- [ ] **Step 2:** Docs. Commit with `feat: share and delete media`.

### Task 19: Open with Musify

**Files:**
- Modify: `AndroidManifest.xml`, `MainActivity.kt`, `MusifyApp.kt`, `player/PlayerViewModel.kt`

**Interfaces:**
- Produces:
  - An intent filter on `MainActivity`: `VIEW`, `DEFAULT`, `BROWSABLE`, schemes `content` and `file`, mime types `audio/*` and `video/*`.
  - `MainActivity` keeps `val externalOpen = MutableStateFlow<ExternalMedia?>(null)`, set in `onCreate` and `onNewIntent` (with `singleTask` from Task 16).
  - `data class ExternalMedia(val uri: String, val mimeType: String?, val displayName: String?)`. The display name comes from `OpenableColumns.DISPLAY_NAME`, read under the granted URI permission.
  - `PlayerViewModel.playExternal(media: ExternalMedia)`:
    - A video follows D7: it is inserted after the current item and plays now. A song starts a new one-item queue. The id is `"ext:" + uri.hashCode()`, so it isn't resolvable and `toState` falls back to the metadata title.
    - Opens `Route.VideoPlayer` for `video/*`, otherwise `Route.NowPlaying`.
    - The URI grant belongs to our app package, so the service process can read it.
  - It works even when `MediaAccess` is `None`: an external open skips the onboarding gate for that item.
- [ ] **Step 1:** Implement, then check on the emulator: `adb shell am start -a android.intent.action.VIEW -d "content://media/external/video/media/<id>" -t video/mp4`. Expected: Musify plays it. Expected: the same with an audio id opens Now Playing.
- [ ] **Step 2:** Docs. Commit with `feat: open audio and video files from other apps`.

### Task 20: Lyrics clean-up, final docs and screenshots

**Files:**
- Modify: `ui/screens/player/NowPlayingScreen.kt` (hide `LyricsCard` when `lyrics.isEmpty()`; keep `fittedTo` for later local lyrics), `ui/screens/player/LyricsScreen.kt` (empty state "No lyrics for this song", no Share button), `README.md`, `docs/ARCHITECTURE.md`, `docs/CODEBASE.md`, `docs/FEATURES.md`, `docs/BACKLOG.md`, `docs/screenshots/*`, and the plan_1 and plan_2 front matter

- [ ] **Step 1:** Make the lyrics changes. Then run `grep -rn "SampleCatalog\|SampleMusicRepository" Musify/app/src` (expected: no matches) and `grep -rn "R.raw" Musify/app/src` (expected: only `DemoMedia.kt`). Check that no control is drawn without a working handler: `grep -rnE 'MusifyIconButton\(.*, \{\}' Musify/app/src` (expected: no matches).
- [ ] **Step 2:** Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`. Expected: all tests pass, lint reports 0 errors, and both APKs build. Check that R8 keeps the `@Serializable` classes: install the release APK, confirm likes persist, and play the demo song and video (resource shrinking must keep both files).
- [ ] **Step 3:** Run the whole Review Focus list on the emulator. Other Android versions are put off (D12): leave B-53 to B-55 in the backlog, and say in the README that the app has been tested on Android 16 only.
- [ ] **Step 4:** Retake the README screenshots (Onboarding, Home, Search, Browse, Library, Playlist, Now Playing, Queue, Videos, Video player, PiP, Settings), at 540 × 1200 PNG.
- [ ] **Step 5:** Docs:
  - Update ARCHITECTURE, CODEBASE and FEATURES to the final state, and README's feature list and roadmap.
  - In BACKLOG, the "Covered by plan_2" section should be empty: delete it, or move anything unfinished to "Left to build".
  - Set this plan's `status: completed`.
  - In plan_1's front matter, set `superseded_by: plan_2_local-media-player.md` for §5 phases 2–3 (plan_1 stays `active` for phase 4).
  - Commit with `docs: local media player docs and screenshots`.

---

## Not in this plan

[BACKLOG.md](../BACKLOG.md) is the full list of what is left: accounts and profile, an online catalog,
podcasts, downloads, casting, real lyrics, separate subtitle files, Android Auto, crossfade, volume
normalizing, tag editing, a widget, tablet layouts, and project work such as CI.

## Self-review notes

- **Coverage of the request:**
  - "load all songs and video": Tasks 3–7 and 13.
  - "play them": Tasks 8, 14 and 19.
  - "play video in background": Task 15, with PiP in Task 16.
  - "surrounding features": Tasks 9–12 and 17–19.
  - The 2026-12-22 answers: D1 in Tasks 3–7 and 20, D2 in Task 13, D3 in Tasks 15–16, D4 in Tasks 2 and 17, D7 in Tasks 8, 10, 11, 14 and 15, designs in Task 0, demo media (D11) in Tasks 1 and 5, one emulator (D12) in Tasks 1, 8 and 20, the list of unfinished features in BACKLOG.md.
- **Consistency:** `MusicRepository`'s members are defined once (Task 5) and used by Tasks 6, 10 and 13. `PlayerState` fields are added in Tasks 8, 11 and 12. `playVideo` is defined in Task 8 and is the only way a video starts from a tap. `BackgroundVideoMode` comes from Task 6 and is used in Tasks 15–17. Id formats are in Global Constraints.
- **Checked for D7:** Media3 1.8.0's `DefaultShuffleOrder.cloneAndInsert` uses a random insertion point (read from the library's bytecode), and `ExoPlayer.setShuffleOrder` exists on the player but not on `MediaController`, so the custom order must live in the service. Check both again on 1.11.1 in Task 8.
- **Risk to check first:** Task 8's `PlayerView` working with an in-process `MediaController` is documented by Media3 ("PlayerView connects to ExoPlayer, MediaController…"). If video frames don't render, the fallback is a local `Binder` in `PlaybackService` that hands the session's `ExoPlayer` to `VideoPlayerScreen` for the surface only. Controls still go through the controller.
