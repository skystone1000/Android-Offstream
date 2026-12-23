---
title: Offstream architecture
last_updated: 2026-12-24
scope: System design of the Offstream Android app (Offstream/app): layers, components, data and control flow, dependencies, and the reasons behind key decisions.
---

# Offstream architecture

Offstream is a single-module Android app (`Offstream/app`), written in Kotlin with Jetpack Compose. It plays the songs
and videos stored on the phone. It runs entirely on the device: there is no backend and no network access. One
demo song and one demo video are bundled in `res/raw`.

All paths below are relative to `Offstream/app/src/main/java/com/skystone1000/offstream/` unless they start with `Offstream/` or `docs/`.

## 1. Big picture

```mermaid
flowchart TD
    subgraph UI
        MA["MainActivity"] --> App["OffstreamApp<br/>(onboarding gate, shell, wiring)"]
        App --> ND["NavDisplay + Navigator"]
        ND --> Screens["ui/screens/*"]
        App --> Sheets["OffstreamSheets<br/>(options, playlists)"]
        App --> PVM["PlayerViewModel"]
    end
    subgraph Playback
        PVM -->|MediaController| PS["PlaybackService<br/>(MediaLibrarySession)"]
        PS --> Exo["one ExoPlayer<br/>songs and videos"]
        Sys["Notification, lock screen,<br/>headset buttons, resume card"] --> PS
        Car["Android Auto"] -->|BrowseTree| PS
        Car -->|covers| AP["ArtworkProvider"]
        W["PlayerWidget<br/>(home screen)"] -->|buttons| PS
    end
    subgraph Data["AppContainer"]
        Lib["LocalMediaLibrary"] --> MS["MediaStoreScanner"]
        UD["UserDataRepository<br/>userdata.json"]
        SR["SessionRepository<br/>queue.json, place.json"]
        Repo["LocalMusicRepository<br/>(MediaIndex + UserData)"]
        Set["SettingsRepository"]
        Art["ArtworkLoader"]
    end
    App --> Repo
    Repo --> Lib
    Repo --> UD
    PS --> Repo
    PS --> UD
    PS --> SR
    PS -->|nowPlaying| W
    SR -->|last queue| W
    PVM --> UD
    MS --> Media[("Android MediaStore")]
```

| Layer | Package | Responsibility |
|---|---|---|
| Host | `MainActivity.kt`, `OffstreamApplication.kt`, `AppContainer.kt` | The single activity (also the picture-in-picture window), and the objects that live as long as the process. |
| Shell / wiring | `OffstreamApp.kt`, `OffstreamSheets.kt`, `EditTags.kt`, `BackupActions.kt`, `PlaylistFiles.kt`, `DeviceActions.kt`, `navigation/` | The onboarding gate, the navigator, the mini player and the tabs, and the only place where screens and sheets are connected to state. |
| Playback | `playback/`, `player/` | The service that owns the player, and the view model that talks to it. |
| Data | `media/`, `data/`, `userdata/`, `settings/` | The media on the phone, what the user did with it, and the settings. |
| Widget | `widget/` | The home-screen widget, drawn without Compose. |
| UI | `ui/screens/`, `ui/components/`, `ui/layout/`, `ui/pip/`, `ui/theme/` | Composables that take state and lambdas. |

The rules that decide something (what to ask for, what plays next, what to do in the background) are plain functions
without Android types, and have unit tests. The Android classes around them are thin.

## 2. Major components

### AppContainer (`AppContainer.kt`)
Made once by `OffstreamApplication` and shared by the UI and the service: `settings`, `userData`, `session` (the last
queue), `library`, `artwork`, `lyrics` and `repository`, plus the coroutine scope they run in. There is no dependency injection framework.

### Media on the phone (`media/`)
- `MediaAccess.kt` has the permission rules per Android version (`requiredPermissions`, `mediaAccess`,
  `onboardingAction`) and the composables that ask (`rememberMediaRequest`, `rememberGrantedMedia`).
- `MediaStoreScanner` reads every song (`IS_MUSIC`) and video into `AudioRow` and `VideoRow`.
- `MediaIndex.build(...)` turns the rows into an immutable, pure-Kotlin index: songs, videos, albums (kept apart by
  `ALBUM_ID`), artists, folders, genres and search. It applies the "hide short audio" and hidden-folder settings, and gives
  files without tags readable names. Of the songs that the settings hide, it only knows to which album they belong (`hiddenIn`), because an edit of the album has to change them too.
- `LocalMediaLibrary` runs the scans one at a time, scans again when MediaStore changes (debounced by 1 s), rebuilds
  the index when the settings change, and exposes `index` (null until the first scan is done), `scanning` and `allFolders`.
  When a scan fails, it keeps the rows from the one before.
- `Sidecars` matches lyrics and subtitle files to the song or video with the same folder and name. The scanner lists them in
  a query of its own, so a failure there doesn't lose the media.
- `ArtworkLoader` loads cover art and video frames off the main thread, with a memory cache and at most a few loads at once. The artwork uri of
  a file ends with the time of its last change (`artworkUriOf`), so everything that remembers covers by it loads a new cover without being told. It
  also finds a cover's color with Palette; `ui/theme/ArtColor.kt` decides which one and how dark it gets.
- `LyricsLoader` reads the lyrics of one song when a player screen asks, from the `.lrc` file or the tags (`Tags.kt`), and keeps the last 20.
- `ExternalMedia.kt` describes a file another app asked Offstream to open.

Ids: songs are `t<MediaStore id>`, videos `v<id>`, albums `al…`, artists `ar…`, folders `f:<path>`, genres `g:<name>`, playlists
`p<time>`, files from other apps `ext:<hash>`. The demo pair is `t-1` and `v-1` (`data/DemoMedia.kt`).

### Editing tags (`media/tags/`)
- `writeTags` makes a copy of an MP3, M4A or FLAC file with other tags. It knows the format from the first bytes, only touches the fields that were changed, copies the
  sound byte for byte, and refuses any file it doesn't fully understand (`CantEditException`). `audioHash` tells whether two files have the same sound.
- `TagEditor` first opens all songs of an edit for writing. Android's permission ends with the screen that asked for it, but an open file stays usable. And only a file that is
  open for writing shows everything: from others, Android hides a recorded place by writing zeros over it, and saving those would really delete it. Then `TagEditor` puts the copy in the song's place without risking it: a backup, the new file, a comparison of the sound, a note that this song is being replaced, then the
  writing, and reading it back. If the writing fails, the backup goes back at once. If the app ends in between, the note is still there at the next
  start, and Offstream offers to restore the song. The backup only goes when the song is known to be whole.
- `SongEditing` (in `AppContainer`, so closing the screens doesn't stop it, but the end of the app's process does) runs an edit and brings the rest up to date. Right after a file has changed, `PlaybackService` reads it again
  at the same place, and drops what it has loaded of the next few songs if the edited one is among them. When Android has scanned the file, the library is scanned too, the queue gets the new names, and `moved` replaces ids in the user's data: Android makes the ids of
  albums and artists from their names, so a renamed album is a new one. An open page follows through `SongEditing.moves`.
- Android asks the user before each edit (`MediaStore.createWriteRequest`, Android 11+), so only the UI can start one (`EditTags.kt`).

### The repository (`data/`)
`MusicRepository` is the read interface the screens use. `LocalMusicRepository(index, userData)` implements it, is
immutable, and `AppContainer.repository` makes a new one off the main thread when either part changes. Ids in playlists and likes that aren't in the index are
skipped, not erased, so hiding a folder or removing an SD card loses nothing.

### User data (`userdata/`) and settings (`settings/`)
- `UserData` holds likes, saved albums and artists, playlists, play counts, recent collections, video positions and the subtitle files the user picked.
  `UserDataOps.kt` has one pure function per change (`toggleLike`, `addToPlaylist`, `forget`, …).
  `UserDataRepository` keeps it in a typed DataStore as JSON (`files/datastore/userdata.json`). A file that can't be
  parsed is replaced with an empty one.
- **Which file an id is** (`StoredFiles.kt`): ids only mean something on this phone, until MediaStore starts over. So `UserData` also stores the folder, name,
  title, artist and length behind every id, and `MediaStore.getVersion`. `matched` looks files up again when that version changes, or when an id is gone: first the same
  folder and name, then the only file with the same name, title, artist and length (within 1 s). In the same place, either the length or the title and artist have to fit too:
  a memory card and the phone can have the same folder and name. A file that isn't there gets a waiting id (`xt:Music/a.mp3`)
  and its real one when it arrives. All ids are replaced in one go, so two songs can swap theirs.
  `UserDataRepository` matches before and after every change and after each scan, off the main thread but inside DataStore's own turn, so that changes stay in order, and `AppContainer.repository` matches to the very scan it shows, so an old id is never taken for another song.
  The last queue stores the version too; after a new one, `AppContainer.savedSession` only keeps songs whose id still has the same title and artist.
- The last queue is kept by `playback/SessionRepository.kt` in `queue.json`, which is written only when the queue changes, and
  `place.json`, which holds the position in it.
- `Stores.kt` has the shared JSON serializer and error handling. Failed reads are tried again, and a failed save is
  reported instead of crashing: creating a playlist then shows a message.
- `Settings` is kept in a Preferences DataStore: background video mode, resume videos, hide short audio, hidden
  folders, leveling the volume, and crossfade. Whether the media permission was ever denied is only true on this phone, so it is in a store of its own (`DeviceState`, `device.preferences_pb`).
- **Backups** (`Backup.kt`, `BackupActions.kt`): one JSON file with the `UserData`, without picked subtitle files, and the `Settings`. A `format` number says when an older version can't read it.
  Restoring is `forPhone` (its ids become this phone's, or wait) and then `plus`, which only adds; the settings are replaced. `Backups` lives in `AppContainer`, so an open question survives the end of the activity behind Android's file picker.
- **Playlist files** (`media/M3u.kt`, `PlaylistFiles.kt`): they only hold paths, often of another device. `findPath` takes the file in the very place if the playlist's folder is known, and otherwise the one whose name and folders fit
  furthest from the end. The title and length in the playlist decide between several, and against a file of which only the name fits, such as another album's `01.mp3`. In doubt it is "not found": a wrong song would be worse than none. Saving asks MediaStore for the full paths (`DATA`), because other players know nothing else.
- **A new phone:** `res/xml/data_extraction_rules.xml` lets Android 12 and newer move `userdata.json` and the settings when a new phone is set up from the old one. MediaStore's version is another one there, so the files are looked up again. Nothing goes to
  Google's cloud backup. Android 11 and older have one rule for both, so nothing moves by itself there (`res/xml/backup_rules.xml`). Data without a version is only trusted after an update of Offstream, not on a new install.

### PlaybackService (`playback/PlaybackService.kt`)
A Media3 `MediaLibraryService` that owns the app's **one** `ExoPlayer`, for songs and videos:

- Audio focus, pause on headphone unplug, a wake lock, and Media3's own media notification. Cover art in the
  notification comes from `ArtworkBitmapLoader`, which asks the shared `ArtworkLoader`.
- **The video track is off by default.** Only the video screen turns it on, so a video in the background plays its sound without decoding pictures.
- **Errors:** an unplayable item is skipped and a message is sent to the UI as a custom session command. After 3 failures in a row it stops (`ErrorPolicy`).
- **History:** counts a play once 30 s or half of a song was heard (`PlayTimeTracker`, `countsAsPlay`), and saves a video's position every 5 s.
- **Last queue:** saved when the queue changes, on pause, and every 30 s, including the shuffle order. Files opened from other apps leave it alone. `onPlaybackResumption` uses it, so a headset's play button and Android's resume card work after the app was closed. `readyRepository()` (`media/LibraryAccess.kt`) gets the library ready for it, at most 3 s, because without the app nobody has started a scan. `PlayButtonReceiver` first checks that there is something to play, because Android ends an app that starts a service for playback and then shows no notification. Without media access nothing is resumed, and the saved queue stays as it is. A queue that had finished starts over.
- **Library for cars:** `BrowseTree` turns the repository into four tabs, lists and songs. A song's id is `<list id>/<track id>`, so a tap plays that list from that song. `onSetMediaItems` resolves it, and also what was asked for by voice.
- **Who may read it:** `mayBrowse` allows Offstream, Android's own controls, apps with access to notifications, and Android Auto. Android needs the service to be exported, and Media3 by default lets every app read a library service and its queue, so `onConnect` turns everyone else away. Only callers over Android's old session interface, which headset buttons use, get the read-only default without the library. `ArtworkProvider` (exported, read-only) gives covers to Offstream, Android itself and Android Auto only. Android's resume card gets its cover from it too.
- **Volume:** only the service sets it. `VolumeControl` holds mute (a session command from the video screen). A song always ends it, also in the background.
- **Crossfade and leveling:** `CrossfadeSink` sits between the player and Media3's own audio output. The player decodes a song faster than it is heard, so the sink can hold the last seconds of one back until the next has arrived, and mix the two (`fadeGains`). It then passes on the new song's times, and that moves the player, the notification and everything else to the next song. So one player is enough, and queue, focus and effects stay as they are. A song with another sample rate or channel count is converted during and after a fade (`PcmConverter`), because the output can only be reopened with a gap. Leveling is here too, because in a fade each song needs its own volume. `fadeMs` says which songs fade. The player calls some of the sink's methods without expecting every kind of error, and an unexpected one would end the app, so the sink turns those into errors that only end the song. If the decoder of the next song fails while that song is still held back, the player moves on to it at once, so up to 14 s of the current song can be lost. Damaged files didn't cause that in tests, because Android's decoders make silence from them. With both settings off, and for videos, the sound goes straight through.
- **Widget:** the service puts the current item in `AppContainer.nowPlaying`, null when it has none or ends. `AppContainer` draws the widget on every change of it or of the library, and once at the start of the process, because Android may have ended the last one without a word. Play goes to `PlayButtonReceiver`, which may start the service. The other buttons only show while the service has a queue, and reach it as `AppContainer.widgetButtons`, because Android doesn't let a widget start a paused service.
- **Picked subtitles:** `PlayerViewModel` saves the file, puts the video into the queue again with it, and goes on from the same place with the same audio track. The first picked file is on by default.
- **Sleep timer** (minutes or end of track), and the broadcasts that let the system equalizer find the player.

Other files: `MediaItems.kt` maps between `Track`, `StoredItem` and `MediaItem` and turns a `PlayerSnapshot` into
`PlayerState`; `VideoQueue.kt` decides where a tapped video goes; `QueueShuffleOrder.kt` is a shuffle order in which
"play next" really plays next; `SessionCommands.kt` names the custom commands and session extras.

### PlayerViewModel (`player/PlayerViewModel.kt`)
The UI's side of the player: a `MediaController` for the service, exposed as `StateFlow<PlayerState>` (queue, up next
in play order, shuffle, repeat, speed, where playback started from, sleep timer, likes, last error). Every player event
rebuilds the state. The position is a flow of its own (`positionMs`), updated every 500 ms while playing, so that only the seek bar,
the mini player's progress line and similar pieces redraw. Commands run in order, and wait until the controller has connected. On the first connection it restores the last queue, paused.

### OffstreamApp (`OffstreamApp.kt`)
- **Gate:** `OnboardingScreen` until Offstream may read audio or video, unless a file from another app is open.
- **Shell:** `ShellLayout` around a `NavDisplay`. Pages are `page<Route.X>` entries, which leave room for the side bar, and the player screens are plain `entry<Route.X>`. `MiniPlayer` and the tabs lie over every route that isn't full screen: `OffstreamBottomBar`, or `OffstreamSideBar` in a window of 600 dp or more. The `NavDisplay` is the same one in both, so nothing restarts when the window changes. Then a snackbar and the open `AppSheet`.
- **Growing player:** a `SharedTransitionLayout` around the shell. The mini player and Now Playing share their bounds and their cover (`playerBounds`, `playerCover`). `NavDisplay` drives the movement on a back gesture, and the bars follow the same progress (`rememberBackProgress`, `barsTransition`), because they aren't part of the page.
- **Screen readers:** `ShellPage` ends above the bars while TalkBack is on (`rememberScreenReader`). Otherwise pages run on behind them.
- **Player screens:** Now Playing shows songs and the video player shows videos. `playerRouteFor` swaps the open one when the queue moves from one kind to the other.
- **Open with:** `MainActivity` passes on a `VIEW` intent as `ExternalMedia`; the shell plays it and opens the matching player.

### Navigator (`navigation/Navigator.kt`)
`Route` lists every destination, and `Tab` the four tabs: Home, Search, Videos and Library. Each tab has its own back
stack. `push` ignores a route that is already on top, `replace` swaps the top one, and `pop` at a tab's root goes to Home.
`NavigatorState.kt` writes the tabs and pages as JSON into the saved state, so they survive Android closing the app. Player screens are left out.

### UI (`ui/`)
- `theme/` has the design tokens. The app is dark-only.
- `components/` has the reusable pieces, including the sheets and dialogs, drag-to-reorder and the settings rows.
- `layout/` has the rules for the window's size as plain functions: side bar or not, picture beside or above the controls, how many columns.
- `screens/` has one package per feature. Screens take state and callbacks and never use the navigator or a view model.
- `screens/video/` holds the video player. The picture and its details share one `Layout` for every window shape, so the video view stays the same one and doesn't go black. `VideoPlayerScreen` turns the video track on while it is visible, applies
  the background mode when it stops being visible, and tells `PipHost` (the activity) whether leaving the app should
  shrink it. Its decisions are in `VideoPolicies.kt`.

## 3. Data and control flow

State flows down and events flow up. `OffstreamApp` and `OffstreamSheets` turn events into navigator, player or user-data calls.

### From the phone to the screen
1. `LocalMediaLibrary.start()` runs once access is granted. The scanner reads MediaStore into rows.
2. `MediaIndex.build` makes the index on a background thread, and `index` emits it.
3. `AppContainer.repository` combines it with `UserData` in a `LocalMusicRepository`, and the screens recompose.

### Playing a song
1. A screen calls `onPlayTracks(tracks, i)`, and `OffstreamApp` calls `playerViewModel.play(...)` with a label, a title and the collection's id.
2. The view model sends the items to the service through the controller, with the context as playlist metadata.
3. The service plays and publishes the notification. Player events come back and become `PlayerState`.

### Playing a video
`playVideo` keeps the queue. The video goes in right after the current item and plays at once; an already queued one is
moved there, and with nothing queued it starts a new queue (`videoQueueAction`). When it ends, the queue goes on.

### Leaving a playing video
| Setting | Home or another app | Back |
|---|---|---|
| Picture-in-picture (default) | A small window. Closing it keeps the sound. | Pauses |
| Keep playing the sound | The sound goes on, with the notification | The sound goes on |
| Pause | Pauses | Pauses |

Where picture-in-picture isn't supported, that mode keeps the sound. Android 12 and up shrink the app by themselves
(`setAutoEnterEnabled`); older versions do it in `onUserLeaveHint`.

## 4. External dependencies and integrations

Versions come from `Offstream/gradle/libs.versions.toml`.

| Dependency | Version | Used for |
|---|---|---|
| Android Gradle Plugin | 9.3.3 | Build. Kotlin support is built in. |
| Kotlin, Compose and serialization plugins | 2.2.10 | Compilation |
| Compose BOM | 2026.02.01 | UI, Material 3, downloadable fonts |
| `material-icons-extended` | 1.7.8 | Icons |
| Navigation 3 | 1.2.1 | `NavDisplay`, `entryProvider` |
| Navigation Event | 1.1.1 | How far a back gesture has come, for the bars |
| Lifecycle | 2.11.0 | `viewModel()`, lifecycle-aware state |
| Media3 (`exoplayer`, `session`, `ui`, `inspector`) | 1.11.1 | Playback, the media session and notification, `PlayerView`, reading lyrics from tags |
| Palette | 1.1.0 | The main colors of a cover |
| DataStore (typed and preferences) | 1.3.0 | User data and settings |
| kotlinx-serialization-json | 1.9.0 | The user data and last queue files |
| kotlinx-coroutines | 1.10.2 | Scans, tickers, flows |
| JUnit 4, coroutines-test | 4.13.2, 1.10.2 | Unit tests |
| Compose UI tests with accessibility checks, Espresso | BOM, 3.7.0 | `ScreensTest`. Compose's own Espresso doesn't run on Android 16. |

At runtime:

- **MediaStore** for the media, with `READ_MEDIA_AUDIO` / `READ_MEDIA_VIDEO` / `READ_MEDIA_VISUAL_USER_SELECTED`, or `READ_EXTERNAL_STORAGE` before Android 13.
- **Foreground service** permissions of type `mediaPlayback`, and a wake lock.
- **Google Fonts provider** downloads Space Grotesk and Inter. Without Google Play services, text uses the system font.
- **The system's equalizer**, share sheet and delete confirmation (Android 11+), and the browser for the privacy policy.
- No internet permission. The manifest also removes `ACCESS_NETWORK_STATE`, which Media3 brings along for streaming. Media3 then takes the kind of network as unknown, which doesn't matter for files.

## 5. Key design decisions

| Decision | Why |
|---|---|
| One player in a `MediaLibraryService` for songs **and** videos | Background playback, the notification and headset buttons come with it, and songs and videos can share a queue. Two players would need rules for which one is in charge. |
| The picture is only decoded while the video screen shows | A video in the background goes on as sound without a second player or a jump, and costs no more than a song. |
| DataStore with JSON instead of a database | What's stored is small (ids, counts, positions) and always read as a whole. The media itself is already in MediaStore's database. |
| An in-memory `MediaIndex` | Search, grouping and sorting are plain Kotlin with unit tests. A test builds 10,000 songs in under 2 seconds. |
| Missing files are skipped, not forgotten | Only deleting a file in Offstream, or "Remove missing songs", takes it out of playlists and likes. The one exception: an id that Offstream never saw a file for is dropped when MediaStore starts over, because it could be any song then. |
| No per-screen view models | Screens are functions of the repository, `PlayerState` and callbacks, so each one has a preview. |
| Navigation 3 with a back stack per tab | The stacks are plain lists the app owns. |
| Own artwork loader instead of an image library | Local thumbnails and embedded covers need Android's own calls anyway. |
| Layouts depend on the window's size, not the device | The same rules then cover split screen, foldables, tablets and a turned phone. No library is needed for four functions. |
| The mini player grows with Compose's own spring, not a fixed 300 ms | With a fixed time the player jumped to its end when closing. |
| Backups that say `musify` can be restored too | That was the app's name until [plan 8](plans/plan_8_rename-to-offstream.md). To Android, Offstream is another app, so such a backup is the only way to bring its likes, play counts and settings along. |
| Dark-only theme with an original brand | Matches the design, and screenshots can be shared. |
| `singleTask` and `configChanges` on the activity | "Open with" and the notification return to the running app, and rotation and picture-in-picture don't recreate it. |

## 6. Known gaps

- Only tested on Android 16. Other versions are in the [backlog](BACKLOG.md) (B-53 to B-55).
- Two different files with the same name, title, artist and length can't be told apart once their folder has changed. A playlist then waits instead of guessing.
- `ScreensTest` draws the real screens in five window shapes and checks what must be visible, and on a phone, upright and sideways and with normal and 200 % text, labels, roles, touch areas, contrast and cut-off text. `ScreenPicturesTest` compares every page and sheet with a picture of it, only on a phone, upright, and only on the Android 16 emulator that the pictures were made on.
- The growing player was smooth in the app's own work (1 to 6 ms a frame) but slower than the old slide on the emulator, which draws without a graphics chip. It wasn't tried on a real phone.
- Android Auto was only checked with `BrowseServiceTest`, not in a car (B-61).

### Where the code differs from the plan

- [plan_1_compose-revamp](plans/plan_1_compose-revamp.md) §2 describes a view model per screen, Coil and a remote catalog. The code has none of them.
- [plan_2_local-media-player](plans/plan_2_local-media-player.md): the queue carries its context as playlist metadata, error messages travel as a session command, and drag handles drag at once instead of after a long press.
- [plan_5_adaptive-and-accessible](plans/plan_5_adaptive-and-accessible.md): the mini player grows with a spring instead of 300 ms, pages end above the bars for TalkBack, the filter chips in Library and Videos have 8 dp more room above and below (their touch areas need it), and the test of the growing cover checks its first picture, not one halfway.
- [plan_6_crossfade-and-tag-editing](plans/plan_6_crossfade-and-tag-editing.md): `CrossfadeSink` asks whether to level (`level: () -> Boolean`) and reads the gain itself, a cover's uri carries the time of the file's last change instead of `ArtworkLoader.forget`, and `PlaybackService` follows edits instead of `PlayerViewModel.onEdited`.
- [plan_7_backup-and-move](plans/plan_7_backup-and-move.md): the question before restoring is kept by `Backups` instead of `AppSheet`, so it survives the end of the activity; a backup made on the same phone keeps its ids; backups may have 32 MB, not 50; `findPath` also takes the title, artist and length; a file in the same folder with the same name also needs the same length, or the same title and artist (D4); and `keepSubtitles` drops picked subtitle files that can't be read here.
- [plan_8_rename-to-offstream](plans/plan_8_rename-to-offstream.md): one change to the look after all. The longer name broke inside the word on Home's quick picks at 200 % text, so they are one per row there. And the test reads a Musify backup that is written out, instead of today's with the name swapped.
