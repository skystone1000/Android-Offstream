---
title: Musify architecture
last_updated: 2026-12-21
scope: System design of the Musify Android app (Musify/app): layers, components, data and control flow, dependencies, and the reasons behind key decisions.
---

# Musify architecture

Musify is a single-module Android app (`Musify/app`), written in Kotlin with Jetpack Compose. It runs
entirely on the device. It has no backend, no network calls and no persistence. Music and video come from
two bundled files in `res/raw`, and the catalog is an in-memory Kotlin object.

All paths below are relative to `Musify/app/src/main/java/com/example/musify/` unless they start with `Musify/` or `docs/`.

## 1. Big picture

```mermaid
flowchart TD
    MA["MainActivity<br/>(single activity, edge-to-edge)"] --> Theme["MusifyTheme<br/>ui/theme"]
    Theme --> App["MusifyApp<br/>(app shell)"]
    App --> Nav["Navigator<br/>navigation/Navigator.kt"]
    App --> PVM["PlayerViewModel<br/>player/PlayerViewModel.kt"]
    App --> Repo["MusicRepository<br/>(SampleMusicRepository)"]
    Repo --> Cat["SampleCatalog<br/>(in-memory data)"]
    PVM --> Exo["Media3 ExoPlayer<br/>res/raw/audio.mp3"]
    App --> ND["NavDisplay<br/>(Navigation 3)"]
    ND --> Screens["ui/screens/*<br/>12 screens"]
    App --> Shell["MiniPlayer + MusifyBottomBar<br/>ui/components/Shell.kt"]
    Screens --> Comps["ui/components/*"]
    Screens -->|"Video only"| Exo2["own ExoPlayer<br/>res/raw/birds.mp4"]
```

There are four layers. Each one depends only on the layers below it:

| Layer | Package | Responsibility |
|---|---|---|
| Host | `MainActivity.kt` | Sets up edge-to-edge and dark system bars, then calls `setContent { MusifyTheme { MusifyApp() } }`. |
| Shell / wiring | `MusifyApp.kt`, `navigation/` | Holds the navigator, player and repository, and maps each `Route` to a screen with its callbacks. Also draws the mini player and bottom bar. |
| State & data | `player/`, `data/` | `PlayerViewModel` owns playback state. `MusicRepository` serves catalog data. |
| UI | `ui/screens/`, `ui/components/`, `ui/theme/` | Composables that only draw. Screens get state and lambdas as parameters, and components are reusable pieces built on theme tokens. |

## 2. Major components

### MainActivity (`MainActivity.kt`)
This is the only activity and the launcher entry (`AndroidManifest.xml`). It calls `enableEdgeToEdge` with
`SystemBarStyle.dark(TRANSPARENT)` for both bars, because the app is dark-only. The manifest declares
`configChanges="orientation|screenSize|screenLayout|keyboardHidden"`, so rotation doesn't recreate the
activity. That is why state held with `remember` (the `Navigator`) survives rotation.

### MusifyApp (`MusifyApp.kt`)
This is the app shell and the only place where screens are connected to state:

- It creates or receives `repository` (default `SampleMusicRepository()`), `navigator` (default
  `Navigator()`) and `playerViewModel` (from `viewModel()`). All three are parameters, so they can be swapped out.
- It collects `playerViewModel.state` with `collectAsStateWithLifecycle()`.
- **Sign-in gate:** while `navigator.signedIn` is false it shows only `WelcomeScreen`.
- It builds a single `PlayerActions` object, which bundles the player callbacks shared by Now Playing, Queue and Lyrics.
- It renders `NavDisplay(backStack = navigator.backStack, ...)` with an `entryProvider` that has one `entry<Route.X>` per route.
  Routes to a collection or artist with an unknown id pop themselves in a `LaunchedEffect`.
- **Transitions:** player routes (`NowPlaying`, `Queue`, `Lyrics`, `Video`) slide up and down. Every other route crossfades.
- **Shell:** it overlays `MiniPlayer` (only when a track is loaded) and `MusifyBottomBar` at the bottom,
  inside `AnimatedVisibility(!navigator.top.isFullScreen)`.
- A `BackHandler` at the root of a non-Home tab sends back to the Home tab.

### Navigator (`navigation/Navigator.kt`)
- `sealed interface Route` lists every destination. Routes are objects, or data classes with ids
  (`SearchResults(initialQuery)`, `Collection(id)`, `Artist(id)`). `isFullScreen` marks the four player routes.
- `enum class Tab(root)`: `Home`, `Search`, `Library`.
- `class Navigator` keeps **one `SnapshotStateList<Route>` per tab**. `backStack` is the active tab's list.
  - `push` ignores a route that is already on top.
  - `pop` removes the top route. At a tab's root it switches to Home, and on Home's root it returns `false`.
  - `select` switches tabs and keeps each tab's stack. Selecting the active tab again pops it back to its root.
  - `signIn` and `signOut` set the gate. `signOut` also resets every stack.
  - `replace` exists but nothing calls it.

### PlayerViewModel (`player/PlayerViewModel.kt`)
This is an `AndroidViewModel` that owns one Media3 `ExoPlayer` for the whole app. It exposes
`StateFlow<PlayerState>`:

- `PlayerState` holds `queue`, `index`, `upNext`, `isPlaying`, `positionMs`, `durationMs`, `shuffle`,
  `repeat` (`RepeatMode.Off/All/One`), `contextTitle`, `contextLabel` and `likedTrackIds`, plus the derived
  `current`, `progress` and `isLiked()`.
- The player is built with music `AudioAttributes` and `handleAudioFocus = true`, and with
  `setHandleAudioBecomingNoisy(true)`, so it pauses when headphones are unplugged.
- `play(tracks, startIndex, contextLabel, contextTitle, shuffle)` builds one `MediaItem` per track. Each
  item has the track id as its media id, but **every URI is `res/raw/audio.mp3`**. With shuffle on and
  `startIndex == 0`, play starts from a random track.
- Commands: `togglePlay` (replays from the start if playback ended), `next`, `previous` (ExoPlayer's
  `seekToPrevious`), `seekTo`, `skipTo(track)`, `toggleShuffle`, `cycleRepeat`, `toggleLike`, `clearUpNext`.
- **Sync model:** every ExoPlayer event (`Player.Listener.onEvents`) calls `sync()`, which rebuilds
  `PlayerState` from the player. While playing, a coroutine ticker in `viewModelScope` updates
  `positionMs` every 500 ms. `upNext` follows the timeline's next-window order, so it respects shuffle.
- `onCleared()` stops the ticker, removes the listener and releases the player.
- Likes live only in memory. They start as `neon-tides`, `golden-hour-static` and `paper-satellites`.

### Data layer (`data/`)
- `model/Models.kt` holds the immutable models: `Artist`, `Track`, `MediaCollection` (album or playlist,
  told apart by `CollectionType`), `Category`, `LibraryItem` (`OfCollection` / `OfArtist`), `LyricLine`
  and `Video`, plus the formatters `Long.formatDuration()` and `Long.formatCount()`. Models carry a
  `Color` instead of an image URL, because the cover art is generated.
- `MusicRepository.kt` defines the `MusicRepository` interface (lookups, home shelves, categories,
  library, videos, lyrics, search), the `SearchResults` type (`isEmpty`, `topArtist`), and the
  `SampleMusicRepository` implementation over `SampleCatalog`. Search is a case-insensitive `contains`
  over artist names, track titles and artist names, album titles and owners, and playlist titles.
  `lyrics(trackId)` returns the same sample lyrics for every track.
- `SampleCatalog.kt` is a Kotlin `object` holding 6 artists, 20 tracks, 6 albums, 7 playlists, the id
  lists for Home's shelves, 2 + 8 categories, 10 library items, 4 videos, and 10 lyric lines timed at
  `4 000 + 7 000·i` ms.

### UI layer (`ui/`)
- `theme/` defines `MusifyColors` (tokens and the cover palette), `Color.shade()` and `Color.tint()`,
  `MusifyColorScheme` (dark only), `MusifyTypography` (Space Grotesk and Inter, loaded as downloadable
  Google Fonts), `LyricsTextStyle`, `Spacing`, `Radii`, and `MusifyTheme`. `MusifyTheme` also provides
  `LocalContentColor = MusifyColors.Text`, so text drawn outside a `Surface` is light.
- `components/` holds reusable composables, each with `@Preview`s: buttons, chips, search fields, cards
  and shelves, rows, player controls, the shell, top bars, `CoverArt`, `Avatar` and `MusifyLogo`. A few
  components use domain types: `TrackRow` and `MiniPlayer` take a `Track`, `TransportControls` takes a
  `RepeatMode`, and `MusifyBottomBar` takes a `Tab`.
- `screens/` has one package per feature. Each screen is a function of its parameters: the repository,
  `PlayerState` and callbacks. Screens never create a ViewModel or touch the `Navigator`. Short-lived UI
  state lives inside them with `rememberSaveable`: selected filters, sort order, grid mode, the
  collection "saved" heart, artist "Following", shuffle toggles and profile switches.
- `VideoScreen` is the exception that owns a resource. It creates its **own** `ExoPlayer` for
  `res/raw/birds.mp4`, shows it through a Media3 `PlayerView` in `AndroidView` (with
  `useController = false`), draws Compose controls over it, and releases the player in `DisposableEffect.onDispose`.

## 3. Data and control flow

State flows down and events flow up. `MusifyApp` turns events into navigator or player calls.

### Starting playback (for example, tapping a track on a playlist)
1. `CollectionScreen` calls `onPlay(tracks, i, shuffle)`.
2. `MusifyApp` turns that into `playerViewModel.play(tracks, i, "Playing from playlist", collection.title, shuffle)`.
3. `PlayerViewModel` sets the queue and context in `PlayerState`, loads the media items into ExoPlayer,
   prepares and plays, then calls `sync()`.
4. ExoPlayer events and the 500 ms ticker keep updating `PlayerState`.
5. `MusifyApp` recomposes with the new `player` state. The mini player appears. `TrackRow`s whose
   `track.id == player.current?.id` turn the title accent-colored and show `EqualizerBars`. The
   `PlayButton` on a collection or artist shows pause when `player.contextTitle` matches that page.

### Navigation
- Screens call callbacks such as `onOpenCollection(id)` and `onBack()`. `MusifyApp` maps them to
  `navigator.push(Route.Collection(id))`, `navigator.pop()`, `navigator.select(Tab.Library)` and so on.
- `NavDisplay` renders whatever is on top of `navigator.backStack`. System back goes to `NavDisplay`'s
  `onBack`, which calls `navigator.pop()`, or to the tab-root `BackHandler`.

### The two players
The music player (`PlayerViewModel`) and the video player (`VideoScreen`) are separate ExoPlayer
instances. When the video starts, `VideoScreen` calls `onStart`, and `MusifyApp` pauses music if it is playing.

### Lyrics timing
Lyric timestamps are written for a full-length song, but the demo audio is only about 6 seconds long.
`fittedTo(durationMs)` in `ui/screens/player/NowPlayingScreen.kt` scales the timestamps down when the
track is shorter than the lyrics. `currentLineIndex()` picks the line to highlight. Both the lyrics card
and `LyricsScreen` use them.

## 4. External dependencies and integrations

Versions come from `Musify/gradle/libs.versions.toml`.

| Dependency | Version | Used for |
|---|---|---|
| Android Gradle Plugin | 9.3.3 | Build. Kotlin support is built into AGP 9, so there is no separate `kotlin-android` plugin. |
| Kotlin Compose compiler plugin | 2.2.10 | Compose compilation |
| Compose BOM | 2026.02.01 | `ui`, `ui-graphics`, `foundation`, `material3`, `ui-tooling(-preview)`, `ui-text-google-fonts` |
| `material-icons-extended` | 1.7.8 | All icons |
| `androidx.core:core-ktx` | 1.19.1 | Kotlin extensions |
| `androidx.activity:activity-compose` | 1.13.0 | `ComponentActivity.setContent`, `enableEdgeToEdge`, `BackHandler` |
| Lifecycle (`viewmodel-compose`, `runtime-compose`) | 2.11.0 | `viewModel()`, `collectAsStateWithLifecycle` |
| Navigation 3 (`runtime`, `ui`) | 1.2.1 | `NavDisplay`, `entryProvider` |
| Media3 (`exoplayer`, `ui`) | 1.8.0 | Audio playback, video playback, `PlayerView` |
| `kotlinx-coroutines-android` | 1.10.2 | The position ticker, `LaunchedEffect` loops |
| JUnit, Compose UI test | 4.13.2 / BOM | Declared as test dependencies. No tests exist yet. |

Integrations at runtime:

- **Google Fonts provider** (`com.google.android.gms.fonts`) downloads Space Grotesk and Inter, using
  the certificates in `res/values/font_certs.xml`. According to the comment in `ui/theme/Type.kt`, text
  falls back to the system font where Google Play services is missing.
- **Bundled media:** `res/raw/audio.mp3` and `res/raw/birds.mp4`, loaded through `android.resource://` URIs.
- **No network, accounts or storage.** The manifest requests no permissions.

Build infrastructure: Gradle 9.5.0 wrapper, foojay toolchain resolver 1.0.0, JDK 17 toolchain,
`compileSdk`/`targetSdk` 37, `minSdk` 26, and `FAIL_ON_PROJECT_REPOS`, so repositories are declared only
in `settings.gradle.kts`. Release builds turn on R8 minify and resource shrinking.

## 5. Key design decisions

| Decision | Why |
|---|---|
| One activity, all-Compose UI | The original app had three activities with XML layouts and no navigation model. One activity with Compose gives one theme, one back stack model, and previews for every screen. |
| One app-wide `PlayerViewModel` | The original `AudioPlayerActivity` created a `MediaPlayer` per screen, leaked its `Timer`, and stopped music when you left the screen. One shared player lets the mini player, Now Playing, Queue and Lyrics show the same state, and it is released in `onCleared`. |
| Media3 ExoPlayer instead of `MediaPlayer` / `VideoView` | It handles audio focus and headphone unplug, has playlist, shuffle and repeat built in, and is the path to `MediaSessionService` for background playback (planned). |
| Navigation 3 with one back stack per tab | Back stacks are plain snapshot lists that the app owns, so keeping each tab's history and popping to root on reselect is simple list code. |
| Stateless screens wired in `MusifyApp` | Screens take state and lambdas, so each one has a `@Preview` with sample data and doesn't depend on navigation or the player. |
| `MusicRepository` interface over an in-memory catalog | The UI can be built and shown with no backend. A remote catalog can be added behind the same interface later. |
| Generated `CoverArt` (color, disc and ring) | No copyrighted artwork and no image loading, so the app ships with no image assets. |
| Dark-only theme with an original brand | Matches the design. The app uses its own name, logo, accent and invented content, so screenshots can be shared without using another service's brand. |
| `configChanges` in the manifest | Rotation doesn't recreate the activity, so `remember`-held state (the navigator) survives it without extra saving code. |

## 6. Known gaps

These are verifiable in the code today:

- No `MediaSessionService`: playback stops when the app process does, and there is no notification or lock-screen control.
- Navigator state is held with `remember`, not saved state, so process death resets navigation and returns to Welcome.
- Likes, saves, follows and settings are in memory only.
- Every track plays the same ~6 s demo file, and every track returns the same lyrics.
- Many controls are visual only (their click handlers are `{}`). [FEATURES.md](FEATURES.md#not-implemented-yet) lists them.
- There are no unit or UI tests.

### Where the code differs from the plan

[plan_1_compose-revamp](plans/plan_1_compose-revamp.md) §2 describes a `…ViewModel` per screen with an
`XScreen`/`XContent` split. The code has no per-screen ViewModels. Screens are stateless and are wired
in `MusifyApp`. §4 also lists a `CollectionHeader` component; the collection header is written inline
in `CollectionScreen`. Coil and kotlinx-serialization, mentioned in the plan's stack, are not dependencies yet.
