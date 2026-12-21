---
title: Musify codebase guide
last_updated: 2026-12-22
scope: Repository layout, what each folder and file is responsible for, entry points, build and run commands, conventions, and where to make common changes.
---

# Musify codebase guide

## Repository layout

```
Android-Spotify-Clone/                 repository root
├── README.md                          project overview and quick start
├── CONTRIBUTING.md                    how to contribute
├── CLAUDE.md                          standing instructions for Claude sessions
├── Screenshots/                       screenshots of the original (2021) Java app
├── docs/
│   ├── ARCHITECTURE.md                system design and decisions
│   ├── CODEBASE.md                    this file
│   ├── FEATURES.md                    user-facing features, end to end
│   ├── BACKLOG.md                     what is missing, faked or only drawn, and which plan covers it
│   ├── plans/                         plan_<N>_<feature-slug>.md
│   ├── audits/                        audit_<N>_<feature-slug>.md (none yet)
│   └── screenshots/                   current app screenshots used by README
└── Musify/                            the Gradle project (open this in Android Studio)
    ├── settings.gradle.kts            plugin and dependency repositories, foojay toolchain resolver, includes :app
    ├── build.gradle.kts               declares plugins (apply false)
    ├── gradle.properties              JVM args, configuration cache, AndroidX
    ├── gradle/libs.versions.toml      version catalog: every library and plugin version
    ├── gradle/wrapper/                Gradle 9.5.0 wrapper
    ├── gradlew, gradlew.bat
    ├── tools/                         make-demo-media.sh and make_demo_video.py: generate the demo song and video
    │                                  (for plan_2 Task 1; the app still bundles the older files until then)
    └── app/
        ├── build.gradle.kts           namespace/appId com.example.musify, SDK levels, Compose, dependencies
        ├── proguard-rules.pro         template only (no custom rules)
        └── src/main/
            ├── AndroidManifest.xml    one launcher activity (MainActivity), no permissions
            ├── res/
            │   ├── drawable/          adaptive launcher icon layers (background, foreground, monochrome)
            │   ├── mipmap-anydpi/     ic_launcher, ic_launcher_round (adaptive icons)
            │   ├── raw/               audio.mp3 (~7 s demo track), birds.mp4 (demo video)
            │   └── values/            strings (app_name), colors, themes (window theme), font_certs (Google Fonts)
            └── java/com/example/musify/   (Kotlin sources, below)
```

There is no `src/test` or `src/androidTest` source set yet.

### Kotlin sources (`Musify/app/src/main/java/com/example/musify/`)

| Path | Responsibility |
|---|---|
| `MainActivity.kt` | The only activity. Sets edge-to-edge with dark system bars, then `setContent { MusifyTheme { MusifyApp() } }`. |
| `MusifyApp.kt` | App shell: the sign-in gate, `NavDisplay` with one `entry<Route.X>` per screen, transitions, the mini player and bottom bar overlay, and back handling at tab roots. **The only place screens are wired to the player and navigator.** |
| `navigation/Navigator.kt` | `Route` (every destination), `Tab`, and `Navigator` (a back stack per tab, push/pop/select, sign in and out). |
| `player/PlayerViewModel.kt` | `PlayerViewModel` (wraps Media3 ExoPlayer), `PlayerState`, `RepeatMode`. |
| `data/model/Models.kt` | Domain models (`Artist`, `Track`, `MediaCollection`, `CollectionType`, `Category`, `LibraryItem`, `LyricLine`, `Video`) and the `formatDuration`/`formatCount` helpers. |
| `data/MusicRepository.kt` | The `MusicRepository` interface, `SearchResults`, and `SampleMusicRepository`. |
| `data/SampleCatalog.kt` | All sample content: artists, tracks, albums, playlists, Home shelf ids, categories, library, videos, lyrics. |
| `ui/theme/Color.kt` | `MusifyColors` tokens and cover palette, `shade()`/`tint()`, `MusifyColorScheme`. |
| `ui/theme/Type.kt` | The Google Fonts provider, the `SpaceGrotesk` and `Inter` families, `MusifyTypography`, `LyricsTextStyle`. |
| `ui/theme/Theme.kt` | `Spacing`, `Radii`, shapes, `MusifyTheme`. |
| `ui/components/Buttons.kt` | `MusifyButton` (`ButtonVariant`, `ButtonSize`), `PlayButton`, `MusifyIconButton`, `IconToggle`. |
| `ui/components/Chips.kt` | `MusifyFilterChip`, `ChipStyle`, `FilterChipRow<T>`. |
| `ui/components/SearchField.kt` | `SearchLauncher` (on the Search tab), `SearchField` (the results input). |
| `ui/components/Cards.kt` | `SectionHeader`, `QuickPickTile`, `MediaCard`, `ShelfItem`, `MediaShelf`, `CategoryTile`, `ExplicitBadge`. |
| `ui/components/Rows.kt` | `EqualizerBars`, `TrackRow`, `LibraryRow`. |
| `ui/components/PlayerControls.kt` | `MusifySeekBar` (tap, drag, accessibility `setProgress`), `TransportControls`. |
| `ui/components/Shell.kt` | `ShellBottomClearance`, `MiniPlayer`, `MusifyBottomBar`. |
| `ui/components/TopBars.kt` | `TabHeader` (avatar, title, actions), `BackBar`. |
| `ui/components/CoverArt.kt` | `CoverArt` (generated art), `Avatar`. |
| `ui/components/MusifyLogo.kt` | `MusifyLogo`. |
| `ui/screens/welcome/` | `WelcomeScreen` |
| `ui/screens/home/` | `HomeScreen`, plus `MediaCollection.toShelfItem()` |
| `ui/screens/search/` | `SearchScreen`, `SearchResultsScreen` |
| `ui/screens/library/` | `LibraryScreen` |
| `ui/screens/collection/` | `CollectionScreen` (both playlists and albums) |
| `ui/screens/artist/` | `ArtistScreen` |
| `ui/screens/player/` | `NowPlayingScreen` (also `PlayerActions`, `PlayerSecondary`, `LyricsCard`, `fittedTo`, `currentLineIndex`), `QueueScreen`, `LyricsScreen` |
| `ui/screens/video/` | `VideoScreen` (its own ExoPlayer for `birds.mp4`) |
| `ui/screens/profile/` | `ProfileScreen` (profile header and settings rows) |

## Entry points

- **App launch:** `MainActivity` (the `MAIN`/`LAUNCHER` intent filter in `AndroidManifest.xml`), then `MusifyApp()`.
- **First screen:** `WelcomeScreen`, until `Navigator.signIn()` runs. Then the Home tab (`Route.Home`).
- **Previews:** every screen and component file has a `@Preview` (except `VideoScreen`, which needs a real
  player). Open the file in Android Studio's split or design view.

## Build and run

Run these from `Musify/`. You need JDK 17 (the foojay resolver can download it) and an Android SDK with API 37.

| Task | Command |
|---|---|
| Build a debug APK | `./gradlew :app:assembleDebug`, which writes `app/build/outputs/apk/debug/app-debug.apk` |
| Install on a running emulator or device | `./gradlew :app:installDebug` |
| Lint | `./gradlew :app:lintDebug`, with reports in `app/build/reports/lint-results-debug.*` |
| Check dependency resolution | `./gradlew :app:dependencies` |
| Release build (R8 + resource shrinking) | `./gradlew :app:assembleRelease`, which writes `app/build/outputs/apk/release/app-release-unsigned.apk` (there is no signing config) |

Lint currently reports 0 errors and 51 warnings, mostly false "typo" hits in `font_certs.xml`, plus an
unused `R.color.musify_accent` and two `String.toUri` suggestions.

## Conventions

### Naming
- Screens are `<Name>Screen` in `ui/screens/<feature>/<Name>Screen.kt`. The KDoc on each screen starts
  with its design number, such as `/** 05 Your Library ... */`.
- Each destination is a `Route.<Name>` in `navigation/Navigator.kt`. Objects are used for singletons, and
  data classes carry ids.
- Callbacks are named `on<Verb><Thing>` (`onOpenCollection`, `onPlayTracks`, `onBack`).
- Components carry the `Musify` prefix only where a Material name would clash (`MusifyButton`,
  `MusifyFilterChip`, `MusifyIconButton`, `MusifySeekBar`, `MusifyBottomBar`).
- Sample data ids are kebab-case slugs: `"late-night-drive"`, `"halcyon-drive"`. Albums are prefixed `album-`.

### Code
- Kotlin official code style (`kotlin.code.style=official` in `gradle.properties`).
- **Screens are stateless with respect to the app.** They take the repository, `PlayerState` and
  lambdas, and never call `viewModel()` or use the `Navigator`. Short-lived UI state (filters, toggles)
  uses `rememberSaveable` inside the screen.
- Components take `modifier: Modifier = Modifier` and apply it to their root.
- Use theme tokens (`MusifyColors`, `MaterialTheme.typography`, `Spacing`, `Radii`) rather than literal
  colors and sizes. Literal colors appear only for one-off gradient stops, such as the Home and Profile header gradients.
- Scrolling screens under the shell end with `Spacer(Modifier.height(ShellBottomClearance))`, so the last
  row clears the mini player and bottom bar.
- Accessibility: icon buttons get a `contentDescription`, titles use `semantics { heading() }`, decorative
  art uses `clearAndSetSemantics {}` or a null description, and the seek bar exposes `progressBarRangeInfo` and `setProgress`.
- Models are `@Immutable` data classes, and every library version lives in `gradle/libs.versions.toml`.
- Content must be original: no real artist names, cover art or lyrics, and no other service's branding.

## Where to look for common tasks

| Task | Where |
|---|---|
| Add a screen | Create `ui/screens/<feature>/<Name>Screen.kt` (stateless, with a `@Preview`), add `Route.<Name>` in `navigation/Navigator.kt` (and to `isFullScreen` if it should hide the shell), and add an `entry<Route.<Name>>` in `MusifyApp.kt` that wires the callbacks. |
| Add a bottom-bar tab | `Tab` in `navigation/Navigator.kt` and `Tabs` in `ui/components/Shell.kt`. |
| Change what happens on a tap | Find the callback in `MusifyApp.kt` first. Screens only raise events. |
| Change playback behaviour | `player/PlayerViewModel.kt`. Add new shared player callbacks to `PlayerActions` in `ui/screens/player/NowPlayingScreen.kt` and to the `actions` built in `MusifyApp.kt`. |
| Add or edit sample content | `data/SampleCatalog.kt` (Home shelves are the `quickPickIds`, `jumpBackInIds` and `madeForYouIds` lists). |
| Add a data source | Implement `MusicRepository` (`data/MusicRepository.kt`) and pass it to `MusifyApp(repository = ...)`. |
| Change search matching | `SampleMusicRepository.search()` in `data/MusicRepository.kt`. |
| Change colors, fonts, spacing, radii | `ui/theme/Color.kt`, `Type.kt`, `Theme.kt`. Mirror token changes in the design canvas. |
| Change a shared UI piece | `ui/components/` (see the table above), then check its `@Preview` and every screen that uses it. |
| Change lyric sync | `fittedTo` and `currentLineIndex` in `ui/screens/player/NowPlayingScreen.kt`, used by `LyricsCard` and `LyricsScreen`. |
| Change the video | `ui/screens/video/VideoScreen.kt` and `res/raw/birds.mp4`. |
| Change the launcher icon | `res/drawable/ic_launcher_*.xml`, `res/mipmap-anydpi/`. |
| Add a dependency | `Musify/gradle/libs.versions.toml`, then `app/build.gradle.kts`. |
| Write a plan or audit | `docs/plans/plan_<N>_<slug>.md` or `docs/audits/audit_<N>_<slug>.md` (see `CLAUDE.md` for numbering). |
