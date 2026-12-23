---
title: Offstream codebase guide
last_updated: 2026-12-24
scope: Repository layout, what each folder and file is responsible for, entry points, build and run commands, conventions, and where to make common changes.
---

# Offstream codebase guide

## Repository layout

```
Android-Offstream/                     repository root
├── README.md                          project overview and quick start
├── CONTRIBUTING.md                    how to contribute
├── CLAUDE.md                          standing instructions for Claude sessions
├── Assets/play-store/                 the Google Play listing, numbered in upload order: icon, feature graphic, screenshots, all Console
│                                      texts and answers, and the privacy policy. Its README has the measured sizes
├── docs/
│   ├── ARCHITECTURE.md                system design and decisions
│   ├── CODEBASE.md                    this file
│   ├── FEATURES.md                    user-facing features, end to end
│   ├── BACKLOG.md                     what is still missing
│   ├── RELEASE-CHECKLIST.md           how to sign, test, build and publish a release
│   ├── plans/                         plan_<N>_<feature-slug>.md
│   ├── audits/                        audit_<N>_<feature-slug>.md (none yet)
│   └── screenshots/                   current app screenshots used by README
└── Offstream/                         the Gradle project (open this in Android Studio)
    ├── settings.gradle.kts            plugin and dependency repositories, foojay toolchain resolver, includes :app
    ├── build.gradle.kts               declares plugins (apply false)
    ├── gradle.properties              JVM args, configuration cache, AndroidX
    ├── gradle/libs.versions.toml      version catalog: every library and plugin version
    ├── gradle/wrapper/                Gradle 9.5.0 wrapper
    ├── gradlew, gradlew.bat
    ├── keystore.properties.template   copy to keystore.properties (not in git) to sign release builds
    ├── tools/                         make-demo-media.sh and make_demo_video.py: generate the bundled demo song and video;
    │                                  make-test-media.sh: songs and videos for testing, into tools/out (not in git)
    │                                  make-test-tones.sh: the small sounds the tests use (in git)
    │                                  screens.sh: compares the pictures of all screens, or makes new ones
    └── app/
        ├── build.gradle.kts           namespace/appId com.skystone1000.offstream, SDK levels, Compose, release signing, dependencies
        ├── proguard-rules.pro         R8 rules: release builds write no debug messages
        └── src/main/
            ├── AndroidManifest.xml    permissions, MainActivity, PlaybackService, ArtworkProvider, widget, play button receiver
            ├── res/
            │   ├── drawable/          adaptive launcher icon layers (background, foreground, monochrome), widget icons and shapes
            │   ├── layout/            the widget: wide, tall and empty
            │   ├── mipmap-anydpi/     ic_launcher, ic_launcher_round (adaptive icons)
            │   ├── raw/               demo_song.mp3, demo_video.mp4 (made by tools/)
            │   ├── values/            strings (app name, widget), dimens (widget corners, also in values-v31), colors, themes (window theme), font_certs (Google Fonts)
            │   └── xml/               data_extraction_rules and backup_rules (what moves to a new phone), automotive_app_desc (Android Auto), player_widget
            └── java/com/skystone1000/offstream/   (Kotlin sources, below)
```

Unit tests are in `app/src/test/java/com/skystone1000/offstream/`, in the same packages as the code they test. They run on
the JVM without an emulator. `media/Rows.kt` there has helpers for building test rows, and `src/test/resources/` has the small songs for the tag tests, which `TagEditingTest` uses too. The tests in
`app/src/androidTest/` need a running emulator and reinstall the app: `BrowseServiceTest` reads the library the way a car does, `CrossfadeSinkTest` plays short tones and measures what would be heard (`CrossfadeSinkErrorsTest`: what happens when the output fails), `TagEditingTest` edits songs that it puts into the phone's library with `TestSongs`, `EditWhilePlayingTest` does so while they play, and `ScreensTest` draws
screens in the window of a phone, a sideways phone, a foldable, a tablet and a split screen, whatever the emulator's own size is. Its `pages_…` and `sheets_canBeUsedByAll_…` tests go through every page and sheet with
Google's accessibility checks, as far as one screenful shows. `ScreenPicturesTest` compares each of them with its picture in `app/src/androidTest/assets/screens/`. `BackupsTest` and `PlaylistImportTest` use real files, but stores of their own.
Both take the pages and sheets from `ScreenCatalog`, so a new one needs a line there, and then `tools/screens.sh record`.

### Kotlin sources (`Offstream/app/src/main/java/com/skystone1000/offstream/`)

| Path | Responsibility |
|---|---|
| `OffstreamApplication.kt`, `AppContainer.kt` | The long-lived objects: settings, user data, last queue, library, artwork, and the repository made from them. Also what is playing, for the widget. |
| `MainActivity.kt` | The only activity: edge-to-edge, picture-in-picture (`PipHost`), and "open with" intents. |
| `OffstreamApp.kt` | The onboarding gate and the app shell: `NavDisplay`, transitions, and what `ShellLayout` shows. **The only place screens are wired to the player, user data and navigator.** |
| `OffstreamSheets.kt` | `AppSheet` (every sheet and dialog) and what their actions do; the equalizer. |
| `DeviceActions.kt` | Sharing files and text, deleting files from the phone, and opening the privacy policy in the browser. |
| `EditTags.kt` | The edit form for a song or album: its state, picking a cover, Android's question, and the offer to restore a song. |
| `BackupActions.kt` | Saving and restoring a backup: the file picker, reading and writing the file, the question and the messages. |
| `PlaylistFiles.kt` | Importing and saving playlist files: the file picker, reading and writing, the messages. |
| `navigation/Navigator.kt` | `Route`, `BrowseKind`, `Tab`, `Navigator`, `playerRouteFor`. |
| `navigation/NavigatorState.kt` | Saving and restoring the tabs and their pages. |
| `media/MediaAccess.kt` | Permission rules per Android version, and asking for them. |
| `media/MediaStoreScanner.kt`, `MediaRows.kt` | Reading MediaStore into rows; folder and title helpers. |
| `media/MediaIndex.kt` | The immutable index: albums, artists, folders, genres, search. |
| `media/M3u.kt` | Reading and writing `.m3u` and `.m3u8`, and finding the song that a path in one means. |
| `media/Genres.kt`, `Sidecars.kt` | Splitting genre tags; matching lyrics and subtitle files to their song or video. |
| `media/LyricsLoader.kt`, `Tags.kt` | Reading lyrics (and `rememberLyrics`); lyrics and ReplayGain in a file's tags. |
| `media/LocalMediaLibrary.kt` | Scanning, and following changes. |
| `media/ArtworkLoader.kt` | Cover art, video frames, and the color of a cover (`rememberArtwork`, `rememberBackdrop`). |
| `media/tags/TagEdit.kt`, `Mp3Tags.kt`, `FlacTags.kt`, `Mp4Tags.kt` | Writing tags and covers into a copy of a song (`writeTags`), and comparing the sound of two files. |
| `media/tags/TagEditor.kt`, `MediaSongFiles.kt` | Replacing songs safely, with a backup; reading and writing them through MediaStore. |
| `media/tags/SongEditing.kt` | An edit from start to end, and what has to follow it: library, queue, user data, open pages. |
| `media/LibraryAccess.kt` | Gets the library ready without the app being open. |
| `media/ArtworkProvider.kt` | Covers for a car's lists, and who may have them. |
| `media/ExternalMedia.kt` | Files opened from other apps, and what an assistant asked to play. |
| `data/model/Models.kt` | `Artist`, `Track`, `MediaCollection`, `LibraryItem`, `Video`, `LyricLine`, and the formatting helpers. |
| `data/MusicRepository.kt`, `LocalMusicRepository.kt` | The read interface for the screens, and its implementation. |
| `data/Lyrics.kt` | Reading LRC text, finding the current line, picking and formatting lines to share. |
| `data/DemoMedia.kt` | The bundled demo song and video. |
| `data/PreviewData.kt` | Invented content for `@Preview`s only. |
| `userdata/` | `UserData` (the stored model), `UserDataOps` (every change as a pure function), `StoredFiles` (which file an id is, and finding it again), `Backup` (the backup file, and adding one to what is there), `UserDataRepository` (DataStore), `Stores.kt` (JSON files, and handling failed reads and saves). |
| `widget/` | The home-screen widget: `WidgetState` (what it shows, plain functions) and `PlayerWidget` (drawing it, and its buttons). |
| `settings/Settings.kt`, `DeviceState.kt` | `Settings`, `BackgroundVideoMode`, `SettingsRepository`; what is only true on this phone, and so is in no backup. |
| `playback/PlaybackService.kt` | The service that owns the player and the media session, and answers cars. |
| `playback/BrowseTree.kt`, `BrowseAccess.kt` | The library as lists for a car, and what a tap plays; who may read them. |
| `playback/PlayButtonReceiver.kt` | Play buttons of headsets, the system and the widget while the app is closed. |
| `playback/PlaybackPolicies.kt` | Rules for errors, counting plays, the sleep timer and restoring the queue. |
| `playback/SessionRepository.kt` | Saving and loading the last queue. |
| `playback/VideoQueue.kt`, `QueueShuffleOrder.kt` | Where a tapped video goes in the queue; shuffle that respects "play next". |
| `playback/VolumeControl.kt` | The player's volume when muted, and how much quieter leveling plays a song. |
| `playback/CrossfadeSink.kt`, `Crossfade.kt`, `Pcm.kt` | Fading and leveling the sound on its way to the output; which songs fade and how; converting sample rates and channels. |
| `playback/MediaItems.kt`, `SessionCommands.kt`, `ArtworkBitmapLoader.kt` | Mapping to and from Media3, custom commands, notification art. |
| `player/PlayerViewModel.kt` | `PlayerViewModel` (a `MediaController` for the service), `PlayerState`, `RepeatMode`. |
| `ui/theme/` | `OffstreamColors`, `shade()`/`tint()`, `ArtColor.kt` (choosing and darkening cover colors), typography, `Spacing`, `Radii`, `OffstreamTheme`. |
| `ui/layout/WindowLayout.kt` | How screens arrange themselves by the window's size: `usesSideBar`, `isSideBySide`, `stackedCoverSize`, `sideCoverSize`, `columns` (`FittingColumns` for grids), `quickPickColumns`, `sideRoom`, `sideInsets`. |
| `ui/pip/Pip.kt` | `PipHost`, `rememberIsInPipMode`, `pipAspect`. |
| `ui/components/Buttons.kt`, `Chips.kt`, `SearchField.kt`, `SortBar.kt`, `Banner.kt` | Buttons, filter chips, search inputs, the sort and grid bar, message banners. |
| `ui/components/Cards.kt`, `Rows.kt`, `VideoItems.kt` | Tiles, cards, shelves, `TrackRow`, `LibraryRow`, `VideoCard`, `VideoRow`. |
| `ui/components/CoverArt.kt`, `OffstreamLogo.kt`, `Subtitles.kt` | Artwork with generated fallback, the logo, subtitle texts for collections. |
| `ui/components/PlayerControls.kt`, `Shell.kt`, `TopBars.kt` | Seek bar and transport; the mini player, bottom bar, side bar and `ShellLayout` around the pages; headers. |
| `ui/components/Sheets.kt`, `ShareLyricsSheet.kt`, `PlaylistDialogs.kt` | Every bottom sheet; the playlist name and confirm dialogs. |
| `ui/components/EditTagsSheet.kt`, `TagForm.kt`, `LabeledField.kt` | The edit form; what is in its fields, what changed and what is wrong; a text field with a label and an error. |
| `ui/components/MissingSongs.kt` | The line on a playlist's page for songs that aren't on the phone, and its wording. |
| `ui/components/ImportPlaylistsSheet.kt` | The playlist files on the phone, to pick one. |
| `ui/components/ScreenReader.kt` | `rememberScreenReader`: whether TalkBack is on. A test can say so with `LocalScreenReader`. |
| `ui/components/Reorder.kt` | Drag-to-reorder for lazy lists, with TalkBack actions. |
| `ui/components/Settings.kt` | `SettingsSection`, `SettingRow`, `ChoiceRow`. |
| `ui/screens/onboarding/` | `OnboardingScreen`: asks for media access |
| `ui/screens/home/`, `search/`, `browse/`, `library/` | Home; Search and its results; Songs, Albums, Artists, Genres, Folders and Playlists; Your Library |
| `ui/screens/collection/`, `artist/` | Album, playlist, folder and genre pages; artist pages |
| `ui/screens/player/` | Now Playing (also `PlayerActions`, `PlayerTopBar`), Queue, Lyrics |
| `ui/screens/videos/` | The Videos tab |
| `ui/screens/video/` | The video player: `VideoPlayerScreen` (layout and lifecycle), `VideoArea` (picture, controls, gestures), `TracksSheet`, `SubtitlePicker`, `VideoPolicies` |
| `ui/screens/settings/` | Settings and Folders |

## Entry points

- **App launch:** `MainActivity`, then `OffstreamApp`. The first screen is `OnboardingScreen` until media access is granted, then Home.
- **Open with:** a `VIEW` intent for `audio/*` or `video/*` also starts `MainActivity`.
- **Playback:** `PlaybackService`, started by the app's `MediaController`, or by a play button through `PlayButtonReceiver`.
  Android Auto and Android's resume card connect to it by themselves.
- **Previews:** every screen and component file has a `@Preview` (except the video player, which needs a real
  player). Open the file in Android Studio's split or design view.

## Build and run

Run these from `Offstream/`. You need JDK 17 (the foojay resolver can download it) and an Android SDK with API 37.

| Task | Command |
|---|---|
| Build a debug APK | `./gradlew :app:assembleDebug`, which writes `app/build/outputs/apk/debug/app-debug.apk` |
| Install on a running emulator or device | `./gradlew :app:installDebug` |
| Unit tests | `./gradlew :app:testDebugUnitTest`, with a report in `app/build/reports/tests/` |
| Tests on an emulator | `./gradlew :app:connectedDebugAndroidTest`. It removes the installed app and its data. The cover test needs the files of `tools/make-test-media.sh --push`. |
| Pictures of all screens | `tools/screens.sh check` compares them on the running emulator and puts what differs in `tools/out/screens/`. After an intended change, `tools/screens.sh record` makes new ones; look at them before committing. |
| Lint | `./gradlew :app:lintDebug`, with reports in `app/build/reports/lint-results-debug.*` |
| Check dependency resolution | `./gradlew :app:dependencies` |
| Release build (R8 + resource shrinking) | `./gradlew :app:assembleRelease`, which writes `app/build/outputs/apk/release/app-release.apk`, or `app-release-unsigned.apk` without `keystore.properties`. Follow [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md) for a release. |

Lint reports 0 errors. Its warnings are mostly false "typo" hits in `font_certs.xml` and newer library versions.

To try the app with files, copy some to an emulator with `adb push song.mp3 /sdcard/Music/` and press **Scan now** in Settings.

## Conventions

### Naming
- Screens are `<Name>Screen` in `ui/screens/<feature>/<Name>Screen.kt`. The KDoc on each screen starts
  with its design number, such as `/** 05 Your Library ... */`.
- Each destination is a `Route.<Name>` in `navigation/Navigator.kt`. Objects are used for singletons, and
  data classes carry ids.
- Callbacks are named `on<Verb><Thing>` (`onOpenCollection`, `onPlayTracks`, `onBack`).
- Components carry the `Offstream` prefix only where a Material name would clash (`OffstreamButton`,
  `OffstreamFilterChip`, `OffstreamIconButton`, `OffstreamSeekBar`, `OffstreamBottomBar`, `OffstreamSideBar`).
- Ids start with their kind: `t` song, `v` video, `al` album, `ar` artist, `f:` folder, `g:` genre, `p` playlist, `ext:` a file from another app.

### Code
- Kotlin official code style (`kotlin.code.style=official` in `gradle.properties`).
- **Screens are stateless with respect to the app.** They take the repository, `PlayerState` and
  lambdas, and never call `viewModel()` or use the `Navigator`. Short-lived UI state (filters, toggles)
  uses `rememberSaveable` inside the screen.
- **Rules are pure functions with tests.** Anything that decides (what to skip, what comes next, what to store) goes in a
  function without Android types, with a JVM test. Write the test first.
- Every change to stored data is an extension on `UserData` in `UserDataOps.kt`.
- Components take `modifier: Modifier = Modifier` and apply it to their root.
- Use theme tokens (`OffstreamColors`, `MaterialTheme.typography`, `Spacing`, `Radii`) rather than literal
  colors and sizes. Literal colors appear only for one-off gradient stops, such as the Home header gradient.
- Scrolling screens under the shell end with `Spacer(Modifier.height(LocalShellClearance.current))`, so the last
  row clears the mini player and bottom bar.
- Layouts ask for the window's size (`BoxWithConstraints` and `WindowLayout.kt`), never for the device or its orientation. Content uses
  `sideInsets()` to stay clear of a camera cutout and Android's buttons; backgrounds don't.
- Accessibility: icon buttons get a `contentDescription`, titles use `semantics { heading() }`, decorative
  art uses `clearAndSetSemantics {}` or a null description, and the seek bar exposes `progressBarRangeInfo` and `setProgress`.
- Text can be twice as large: use `heightIn(min = …)` with vertical padding, not `height`, around text. What can be tapped takes 48 dp, also when it is drawn smaller.
- Everything clickable gets a `Role`. A card whose picture can show while its text is behind the mini player gets `readAs(…)`, because TalkBack leaves out covered text.
- Text that changes by itself is read again each time it has TalkBack's focus. Round it, as `spokenPosition` does.
- Models are `@Immutable` data classes, and every library version lives in `gradle/libs.versions.toml`.
- Content must be original: no real artist names, cover art or lyrics, and no other service's branding.

## Where to look for common tasks

| Task | Where |
|---|---|
| Add a screen | Create `ui/screens/<feature>/<Name>Screen.kt` (stateless, with a `@Preview`), add `Route.<Name>` in `navigation/Navigator.kt` (and to `isFullScreen` if it should hide the shell), and add a `page<Route.<Name>>` (or an `entry<Route.<Name>>` if it is full screen) in `OffstreamApp.kt` that wires the callbacks. |
| Add a tab | `Tab` in `navigation/Navigator.kt` and `Tabs` in `ui/components/Shell.kt`. |
| Change what happens on a tap | Find the callback in `OffstreamApp.kt` first. Screens only raise events. |
| Change what a car shows | `playback/BrowseTree.kt`, with a test in `BrowseTreeTest` |
| Change playback behaviour | What the player does by itself: `playback/PlaybackService.kt`. What the UI asks of it: `player/PlayerViewModel.kt`. Add new shared player callbacks to `PlayerActions` in `ui/screens/player/NowPlayingScreen.kt` and to the `actions` built in `OffstreamApp.kt`. |
| Change what is found on the phone | `MediaStoreScanner.kt` (what is read) and `MediaIndex.kt` (how it's grouped and named). |
| Store something new about the user | A field with a default in `userdata/UserData.kt`, an operation in `UserDataOps.kt`, and a test. If it holds ids, add it to `idsInUse` and `withIds` in `StoredFiles.kt` too. |
| Add a setting | `settings/Settings.kt` (field with a default, and key; it goes into backups), then a row in `SettingsScreen.kt`. |
| Add an action to the `…` menus | `ItemActions` in `ui/components/Sheets.kt`, wired in `OffstreamSheets.kt`. |
| Edit another kind of tag or file | `TagEdit` and the writers in `media/tags/`, with a test in `TagWritingTest`; the fields: `TagForm.kt`; the types that show "Edit": `EDITABLE_TYPES` in `EditTags.kt`. |
| Change search matching | `MediaIndex.search()`; playlists are added in `LocalMusicRepository.search()`. |
| Change content in previews | `data/PreviewData.kt`. |
| Change colors, fonts, spacing, radii | `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`. Mirror token changes in the design canvas. |
| Change a shared UI piece | `ui/components/` (see the table above), then check its `@Preview` and every screen that uses it. |
| Change how lyrics are read or followed | `parseLyrics` and `currentLineIndex` in `data/Lyrics.kt`; where they come from: `media/LyricsLoader.kt`. |
| Change colors taken from covers | `ui/theme/ArtColor.kt`. |
| Change what happens when leaving a video | `VideoPolicies.kt` and `rememberVideoPlayback` in `VideoPlayerScreen.kt`. |
| Change the demo song or video | `Offstream/tools/`, then `data/DemoMedia.kt` if the length changes. |
| Change the launcher icon | `res/drawable/ic_launcher_*.xml`, `res/mipmap-anydpi/`. The icon and the feature graphic in `Assets/play-store/` show it too. |
| Read, store or pass on something new about the user | Also change `Assets/play-store/05-listing-text/PRIVACY-POLICY.md`, and the Data safety answers in `PLAY-CONSOLE-TEXT.md` next to it. Don't move or rename the policy: Google Play and the app (`PRIVACY_POLICY_URL` in `DeviceActions.kt`) link to its page on GitHub. `PrivacyPolicyTest` fails if it is gone. |
| Add a dependency | `Offstream/gradle/libs.versions.toml`, then `app/build.gradle.kts`. |
| Write a plan or audit | `docs/plans/plan_<N>_<slug>.md` or `docs/audits/audit_<N>_<slug>.md` (see `CLAUDE.md` for numbering). |
