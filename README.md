# Musify

A music and video streaming app for Android in the style of Spotify, built with **Kotlin** and **Jetpack Compose**.
It has a home feed, search, a library, playlists and artist pages, a full-screen player with a queue and synced
lyrics, and a video player. All of it runs on sample data and bundled demo media.

Musify uses its own brand: the name, an orange accent, a generated logo, and invented artists, songs and lyrics.
It is not affiliated with Spotify and uses none of Spotify's names, logos or artwork.

## Screenshots

| Welcome | Home | Search | Search results |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/welcome.png" width="200" alt="Welcome screen"> | <img src="docs/screenshots/home.png" width="200" alt="Home feed"> | <img src="docs/screenshots/search.png" width="200" alt="Search and browse categories"> | <img src="docs/screenshots/search-results.png" width="200" alt="Search results"> |

| Library | Playlist | Artist | Now Playing |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/library.png" width="200" alt="Your Library"> | <img src="docs/screenshots/playlist.png" width="200" alt="Playlist with mini player"> | <img src="docs/screenshots/artist.png" width="200" alt="Artist page"> | <img src="docs/screenshots/now-playing.png" width="200" alt="Now Playing"> |

| Queue | Lyrics | Video | Profile |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/queue.png" width="200" alt="Play queue"> | <img src="docs/screenshots/lyrics.png" width="200" alt="Synced lyrics"> | <img src="docs/screenshots/video.png" width="200" alt="Video player"> | <img src="docs/screenshots/profile.png" width="200" alt="Profile and settings"> |

Screenshots of the original Java version are in [`Screenshots/`](Screenshots/).

## Features

- **Home:** greeting by time of day, filter chips, quick-pick tiles, and "Jump back in" and "Made for you" shelves.
- **Search:** browse by category, then live search across songs, artists, albums and playlists, with filters.
- **Your Library:** filter by playlists, artists, albums or downloaded; sort by recent or A–Z; list or grid view.
- **Playlists, albums and artists:** header art, shuffle and play, track lists that highlight the playing song, and discography.
- **Player:** a mini player above the bottom bar, plus a full-screen player with seek, shuffle, repeat (off / all / one), likes and a lyrics card.
- **Queue:** what's playing now and what's next, with "Clear queue".
- **Lyrics:** a full-screen view that follows playback, scaled to the track's real length.
- **Video:** Media3 playback of a bundled clip with custom Compose controls. Music pauses when a video starts.
- **Profile:** account header and settings rows (audio quality, normalize volume, offline mode and more).
- A separate back stack for each bottom tab, and system back that behaves the way Android users expect.

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose (BOM 2026.02.01), Material 3, Material icons |
| Navigation | Navigation 3 (`NavDisplay`), one back stack per tab |
| Playback | Media3 ExoPlayer 1.8, with audio focus and pause on headphone unplug |
| State | `AndroidViewModel` + `StateFlow`, coroutines |
| Fonts | Space Grotesk and Inter as downloadable Google Fonts |
| Build | Gradle 9.5 wrapper, Android Gradle Plugin 9.3, version catalog, JDK 17 toolchain |
| SDK | minSdk 26, compileSdk / targetSdk 37 |

## Getting started

### Requirements

- Android Studio (a recent stable release that supports AGP 9.3), or just the Android SDK command-line tools.
- JDK 17. Gradle downloads a matching JDK automatically through the toolchain resolver if you don't have one.
- An emulator or device running Android 8.0 (API 26) or newer.

### Build and run

The Gradle project is in the `Musify/` folder, not the repository root.

```bash
git clone https://github.com/skystone1000/Android-Spotify-Clone.git
cd Android-Spotify-Clone/Musify
./gradlew :app:installDebug
```

Or open the `Musify/` folder in Android Studio and press **Run**.

To build the APK without installing it:

```bash
./gradlew :app:assembleDebug
```

The APK is written to `Musify/app/build/outputs/apk/debug/app-debug.apk`.

On the Welcome screen, any of the three buttons signs you in. There is no real account system yet.

## Project structure

```
Musify/app/src/main/java/com/example/musify/
├── MainActivity.kt            single activity, edge-to-edge, sets MusifyApp()
├── MusifyApp.kt               app shell: NavDisplay, mini player, bottom bar
├── navigation/Navigator.kt    Route keys, tabs, per-tab back stacks
├── player/PlayerViewModel.kt  ExoPlayer wrapper exposing StateFlow<PlayerState>
├── data/
│   ├── model/Models.kt        Track, Artist, MediaCollection, Category, LyricLine, Video
│   ├── MusicRepository.kt     repository interface + SampleMusicRepository
│   └── SampleCatalog.kt       in-memory sample artists, tracks, albums, playlists
└── ui/
    ├── theme/                 colors, typography, spacing, MusifyTheme
    ├── components/            reusable design-system components (each with @Preview)
    └── screens/               welcome, home, search, library, collection, artist,
                               player (now playing, queue, lyrics), video, profile
```

Demo media is in `Musify/app/src/main/res/raw/` (`audio.mp3`, `birds.mp4`).

## Design

Every screen was designed first and then built in Compose from shared components. The design tokens are:

| Token | Value |
|---|---|
| Background / surface / raised | `#0D0D10` / `#17171C` / `#22222A` |
| Text / muted / subtle | `#F5F3EF` / `#A9A7B0` / `#8A8893` |
| Accent (on-accent) | `#FF7A3D` (`#1A0B03`) |
| Display / body type | Space Grotesk / Inter |

Cover art is generated (a solid color with a disc and ring), so the app ships with no image assets.
The full token list and component inventory are in [docs/PLAN.md](docs/PLAN.md#4-component-library-built-from-the-design).

## Roadmap

The full plan, including the analysis of the original Java app, is in [docs/PLAN.md](docs/PLAN.md). In short:

- [x] **Phase 0:** modern build (Gradle 9, AGP 9, Kotlin, version catalog).
- [x] **Phase 1:** Compose UI for every screen, a component library, Navigation 3, Media3 player and video.
- [ ] **Phase 2:** background playback with a `MediaSessionService` and notification, queue reordering, Room for likes and playlists, DataStore settings.
- [ ] **Phase 3:** a real royalty-free catalog (for example Jamendo), artwork loading, Hilt, downloads.
- [ ] **Phase 4:** artwork-based colors, shared-element player transition, tablet layouts, an accessibility pass, Android Auto.

### Known limitations

- The bundled `audio.mp3` is about 6 seconds long and stands in for every track, so songs advance quickly.
- Playback stops when the app is closed; there is no media notification yet.
- The current screen isn't restored if Android ends the app in the background.
- The queue's drag handle is for show only, and likes and settings are kept in memory.
- There are no automated tests yet.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) for how to set up the project,
the coding conventions, and how to open a pull request.

## License

This repository doesn't have a license file yet, so default copyright applies. Ask the maintainer before reusing the code.
