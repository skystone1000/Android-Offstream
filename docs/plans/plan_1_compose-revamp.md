---
title: Musify — Compose revamp and streaming-app plan
status: active
last_updated: 2026-12-22
scope: Analysis of the original Java app, the move to Jetpack Compose, target architecture, screen and component inventory, design tokens, and the phase 0–4 roadmap. Phases 0–1 are done, phases 2–3 were replaced by plan_2, and phase 4 is open.
superseded_sections: §5 Phases 2 and 3, by plan_2_local-media-player.md
---

# Musify — Compose revamp and streaming-app plan

Musify is a music-streaming app in the style of the big streaming services, built as a learning project.
This plan covers where the project is today, how it moves to Jetpack Compose, and the work to reach a full
streaming-app feature set. The UI comes from the Musify design (published as a Claude design artifact) and is
built as a Compose component library in `app/src/main/java/com/example/musify/ui`.

> Brand note: the app keeps its own name, **Musify**, its own logo and a tangerine accent. It does not use
> another service's name, logo, colors or artwork, so the app and its screenshots can be shared freely.

---

## 1. Where the project is today (Dec 2021 snapshot)

| Area | State |
|---|---|
| Language | Java only, 3 activities, ~150 lines of code |
| UI | XML layouts with `ConstraintLayout`, PNG icons, one gradient drawable |
| Build | AGP 4.1.2, Gradle 6.5, `jcenter()` (shut down), compileSdk 31, Java 8 |
| Screens | `MainActivity` (two buttons), `AudioPlayerActivity` (now-playing mock), `VideoPlayerActivity` (`VideoView`) |
| Playback | `MediaPlayer` created per activity from `res/raw/audio.mp3`; no service, stops when the screen goes |
| Data | Everything hard-coded in XML (song "Born For This", artist "The Score") |
| Tests | Template tests only |

### Problems found

1. **Build cannot run on a current toolchain.** AGP 4.1 + Gradle 6.5 do not support JDK 17+, and `jcenter()` no longer serves.
2. **Leaks and crashes in `AudioPlayerActivity`.** The `Timer` that updates the seek bar is never cancelled and
   the `MediaPlayer` is never released; after `stop()` the player cannot `start()` again without `prepare()`.
   The progress listener calls `seekTo` on every programmatic update too (it ignores `fromUser`), causing stutter.
3. **Playback is tied to an activity.** Leaving the screen kills the music; no notification, no lock-screen controls.
4. **Layout bugs.** The volume `SeekBar` and the "Lyrics" button are both pinned under the same view and overlap;
   fixed 350dp artwork overflows small screens; spacer PNG (`emptyp.png`) used for layout.
5. **No navigation model.** Launcher screen is a debug menu; back stack is plain activities.
6. **Not themable.** Colors are literals in XML, light theme is the default purple template.

What is worth keeping: the app name, the "playing from your library" now-playing concept, the bundled demo
audio/video in `res/raw`, and the dark gradient mood.

---

## 2. Target architecture

```
Musify/
  app/
    src/main/java/com/example/musify/
      MainActivity.kt              single activity, edge-to-edge, hosts MusifyApp()
      MusifyApp.kt                 scaffold: NavDisplay + MiniPlayer + bottom bar
      navigation/                  Route keys (Navigation 3), tab back stacks
      data/
        model/                     Track, Album, Artist, Playlist, Category, …
        SampleCatalog.kt           in-memory catalog (phase 1)
        MusicRepository.kt         interface; Fake + (phase 3) remote impls
      player/
        PlayerViewModel.kt         wraps Media3 ExoPlayer, exposes StateFlow<PlayerState>
        PlaybackService.kt         (phase 2) MediaSessionService, notification, lock screen
      ui/
        theme/                     Color, Type, Shape, Spacing, MusifyTheme
        components/                design-system components (see §4)
        screens/
          welcome/  home/  search/  library/  collection/  artist/
          player/   queue/  lyrics/  video/   profile/
```

**Stack:** Kotlin 2.2, AGP 9.3 (built-in Kotlin), Gradle 9.5, JDK 17 toolchain, Compose BOM 2026.02,
Material 3, Navigation 3, Lifecycle ViewModel, Media3 ExoPlayer/Session, Coil 3 (remote artwork, phase 3),
kotlinx-serialization (route keys). Hilt and Room come in phase 3 when there is real data to inject and cache.

**State pattern:** each screen has a `…ViewModel` exposing one `StateFlow<…UiState>`; screens are split into a
stateful `XScreen(viewModel)` and a stateless `XContent(state, onAction)` so every screen has previews and
screenshot tests with fake state.

**Playback:** one `PlayerViewModel` for the whole app (later bound to `PlaybackService`), so the mini player,
full player, queue and lyrics all read the same `PlayerState` (`current`, `isPlaying`, `positionMs`,
`durationMs`, `shuffle`, `repeat`, `queue`).

---

## 3. Screens (from the design)

| # | Screen | Key contents | Phase |
|---|---|---|---|
| 1 | Welcome | Logo, tagline, Sign up free / Continue with phone / Log in | 1 |
| 2 | Home | Greeting + avatar, filter chips (All/Music/Podcasts), 2×4 quick-pick grid, "Jump back in", "Made for you", "Popular artists" shelves | 1 |
| 3 | Search | Search field, "Start browsing" and "Browse all" colored category tiles | 1 |
| 4 | Search results | Live query, filter chips, top result card, songs, artists, albums | 1 |
| 5 | Your Library | Avatar + title, filter chips (Playlists/Artists/Albums/Downloaded), sort row, list/grid toggle, items | 1 |
| 6 | Playlist / Album | Art-color gradient header, cover, title, owner, meta, actions (like, download, more), big play + shuffle, track list | 1 |
| 7 | Artist | Hero image header, monthly listeners, Follow, play, Popular tracks, Discography shelf | 1 |
| 8 | Now Playing | Context header, large artwork, title/artist + like, seek bar with times, shuffle/prev/play/next/repeat, devices/share/queue, lyrics preview card | 1 |
| 9 | Queue | Now playing row, "Next in queue" reorderable list, "Next from: playlist" | 2 |
| 10 | Lyrics | Full-screen scrolling lyrics on art color, current line highlighted, mini transport | 2 |
| 11 | Video | Media3 `PlayerView` with Compose controls (replaces `VideoPlayerActivity`) | 1 |
| 12 | Profile & Settings | Avatar, followers/following, playlists, settings list (audio quality, downloads, theme) | 2 |
| — | Mini player | Persistent above bottom nav on every tab; tap opens Now Playing | 1 |
| — | Bottom nav | Home, Search, Your Library | 1 |

---

## 4. Component library (built from the design)

All in `ui/components`, each with `@Preview`s, using only theme tokens.

| Component | Used by |
|---|---|
| `MusifyButton` (Primary / Secondary / Outline / Text, sizes) | Welcome, Artist Follow, dialogs |
| `PlayButton` (large tangerine circle, play/pause morph) | Collection, Artist, Player |
| `IconToggle` (like heart, shuffle, repeat with active dot) | Player, rows |
| `FilterChip` row | Home, Search results, Library |
| `SearchField` | Search |
| `SectionHeader` (title + optional "Show all") | Home, Artist, Search |
| `QuickPickTile` (art + title, 2-col grid) | Home |
| `MediaCard` (square/circle art, title, subtitle) + `MediaShelf` (LazyRow) | Home, Artist, Search |
| `CategoryTile` (colored tile with tilted art) | Search |
| `TrackRow` (index/art, title, artist, explicit badge, playing indicator, more) | Collection, Artist, Search, Queue |
| `LibraryRow` (square/circle art, title, type · owner, pinned) | Library |
| `CoverArt` (generated gradient art with initials until real artwork exists) | everywhere |
| `CollectionHeader` (gradient from art color, cover, meta) | Playlist/Album |
| `SeekBar` (thin track, thumb on drag, elapsed/remaining) | Player, Lyrics |
| `TransportControls` | Player, Lyrics |
| `MiniPlayer` (art, title/artist, device/play, progress line) | App scaffold |
| `MusifyBottomBar` | App scaffold |
| `EqualizerBars` (animated now-playing indicator) | TrackRow, MiniPlayer |

**Tokens** (`ui/theme`): background `#0D0D10`, surface `#17171C`, surface-raised `#22222A`,
divider `#26262E`, outline `#5A5864`, text `#F5F3EF` / `#A9A7B0` / `#8A8893` (subtle text
raised from `#6E6C76` for contrast), accent tangerine `#FF7A3D`
(on-accent `#1A0B03`), plus 8 category colors. Type: Space Grotesk (display/titles) + Inter (body/labels)
via downloadable Google Fonts (the certs already in `res/values/font_certs.xml`). Spacing scale 4/8/12/16/24/32;
radii 4 (art), 8 (tiles), 999 (chips, buttons).

---

## 5. Phased delivery

### Phase 0 — Modernise the build (this change)
- [x] Gradle 9.5 wrapper, AGP 9.3.3, version catalog, `mavenCentral()` instead of `jcenter()`.
- [x] Kotlin + Compose compiler plugin, compileSdk/targetSdk 37, minSdk 26, JDK 17 toolchain.
- [x] Remove `AppCompat` activities and XML layouts; one `ComponentActivity`, edge-to-edge.
- [ ] CI (GitHub Actions: `assembleDebug`, `lint`, unit tests).

### Phase 1 — Compose UI with sample data (this change: UI + components)
- [x] Theme and the component library in §4.
- [x] All phase-1 screens in §3 on a `SampleCatalog`; Navigation 3 with a back stack per tab.
- [x] `PlayerViewModel` on Media3 ExoPlayer, playing the bundled `res/raw/audio.mp3` for every sample track,
      shared by mini player and Now Playing (fixes the leaks in §1).
- [x] Video screen on Media3.
- [ ] Screenshot tests (Roborazzi) of every screen preview; Compose UI tests for player controls.

### Phase 2 — Real player behaviour
- `PlaybackService` (`MediaSessionService`): background playback, media notification, lock screen, Bluetooth keys, audio focus.
- Queue (reorder, remove, play next), shuffle/repeat modes, gapless, crossfade setting.
- Lyrics screen with time-synced lines (LRC format in assets).
- Liked songs and playlists persisted with Room; create / rename / delete playlist; add to playlist sheet.
- Profile & Settings screen, DataStore preferences.

### Phase 3 — Real content
- `MusicRepository` backed by a royalty-free catalog API (e.g. Jamendo or the Free Music Archive), Retrofit/Ktor + Coil artwork.
- Hilt DI, offline cache in Room, paging for search results.
- Downloads with WorkManager + Media3 download cache.
- Accounts (local or Firebase Auth) to back the Welcome screen.

### Phase 4 — Polish
- Dynamic header color from artwork (Palette), shared-element transition mini player → Now Playing.
- Tablet / foldable layouts (list-detail), landscape player.
- Accessibility pass (TalkBack labels, 48dp targets, font scaling), baseline profile, R8.
- Android Auto (Media3 already exposes the session), home-screen widget.

---

## 6. Migration map (old → new)

| Old | New |
|---|---|
| `MainActivity` (debug buttons) | `MainActivity` hosting `MusifyApp()`; Welcome → Home |
| `AudioPlayerActivity` + `activity_audio_player.xml` | `ui/screens/player/NowPlayingScreen.kt` + `PlayerViewModel` |
| `VideoPlayerActivity` + `VideoView` | `ui/screens/video/VideoScreen.kt` (Media3 `PlayerView` in `AndroidView`) |
| `gradient_background.xml` | `Brush.verticalGradient` in `CollectionHeader` / player background |
| PNG icons (`green_heart`, `kebab_menu`, …) | Material Symbols vectors via `material-icons-extended` |
| `res/font/ubuntu.xml` | `ui/theme/Type.kt` (Space Grotesk + Inter, downloadable) |
| `res/raw/audio.mp3`, `birds.mp4` | kept as demo media |

## 7. Risks and decisions

- **Artwork & licensing:** no copyrighted covers or brand assets; sample art is generated (`CoverArt`: solid color, disc and ring) until a
  royalty-free catalog is wired in (phase 3).
- **Single module first.** Feature modules are worth it once phase 3 adds data layers; packages are already
  split so the move is mechanical.
- **Navigation 3** (stable) over navigation-compose: back stacks are plain state lists, which suits per-tab stacks.

## 8. Known limitations of this change

- The bundled `audio.mp3` is about 6 seconds long and stands in for every track, so songs auto-advance quickly.
  Lyric timings are scaled to the real duration (`fittedTo`) so the synced view still moves.
- Playback lives in an `AndroidViewModel`, not a `MediaSessionService`: no notification or background playback yet (phase 2).
- The navigation back stack is not saved across process death.
- The queue's drag handle is visual only; reordering is phase 2.
- Shuffle, repeat, liked songs and the synced Lyrics and Profile screens are in, ahead of phase 2,
  but liked songs and settings are in memory only.
