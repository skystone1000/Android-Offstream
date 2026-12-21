# Musify

A music and video streaming app for Android in the style of Spotify, built with **Kotlin** and **Jetpack Compose**.
It has a home feed, search, a library, playlists and artist pages, a full-screen player with a queue and synced
lyrics, and a video player. All of it runs on the device with sample data and bundled demo media. There is
no backend and no account system.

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

Screenshots of the original 2021 Java version are in [`Screenshots/`](Screenshots/).

## What's in the app

- **Home:** greeting by time of day, quick-pick tiles, and "Jump back in", "Made for you" and "Popular artists" shelves.
- **Search:** browse tiles, then live search across songs, artists, albums and playlists, with filters.
- **Your Library:** filter, sort, and switch between list and grid.
- **Playlists, albums and artists:** play, shuffle, track lists that highlight the playing song, and discography.
- **Player:** a mini player plus a full-screen player with seek, shuffle, repeat, likes, a queue and synced lyrics.
- **Video:** Media3 playback of a bundled clip with custom controls. Music pauses when a video starts.
- **Profile:** profile header, settings rows and log out.

[docs/FEATURES.md](docs/FEATURES.md) describes how each feature works, and [docs/BACKLOG.md](docs/BACKLOG.md) lists what isn't built yet.

## Run it locally

### Requirements

- Android Studio (a recent stable release that supports AGP 9.3), or just the Android SDK command-line tools with API 37.
- JDK 17. Gradle downloads a matching JDK automatically through the toolchain resolver if you don't have one.
- An emulator or device running Android 8.0 (API 26) or newer.

### Build and install

The Gradle project is in the `Musify/` folder, not the repository root.

```bash
git clone https://github.com/skystone1000/Android-Spotify-Clone.git
cd Android-Spotify-Clone/Musify
./gradlew :app:installDebug
```

Or open the `Musify/` folder in Android Studio and press **Run**.

Other useful commands, all run from `Musify/`:

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:lintDebug
```

The debug APK is written to `Musify/app/build/outputs/apk/debug/app-debug.apk`. On the Welcome screen,
any of the three buttons signs you in.

## Documentation

Read these in order to go from an overview to the details:

| Doc | Read it to learn |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | The system design: layers, the app shell, navigation, the shared player, the data layer, data and control flow, dependencies, and why each key decision was made. |
| [docs/CODEBASE.md](docs/CODEBASE.md) | What every folder and file is responsible for, entry points, build commands, conventions, and where to make common changes. |
| [docs/FEATURES.md](docs/FEATURES.md) | Every user-facing feature, end to end, with the files that implement it. |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Everything still missing, faked or only drawn, and which plan covers it. |
| [docs/plans/](docs/plans/) | Numbered plans (`plan_<N>_<feature-slug>.md`). [plan_1_compose-revamp](docs/plans/plan_1_compose-revamp.md) covers the analysis of the original Java app, the Compose migration, design tokens and the phase 0–4 roadmap. [plan_2_local-media-player](docs/plans/plan_2_local-media-player.md) turns Musify into an on-device music and video player with background video playback. |
| [docs/audits/](docs/audits/) | Numbered audits (`audit_<N>_<feature-slug>.md`). None yet. |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Setup, coding guidelines, and how to open a pull request. |
| [CLAUDE.md](CLAUDE.md) | The standing protocol for Claude sessions working in this repo, including how docs are kept in sync. |

### Tech stack at a glance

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

## Roadmap

The details are in [plan_1_compose-revamp](docs/plans/plan_1_compose-revamp.md#5-phased-delivery). In short:

- [x] **Phase 0:** modern build (Gradle 9, AGP 9, Kotlin, version catalog).
- [x] **Phase 1:** Compose UI for every screen, a component library, Navigation 3, a Media3 player and video.
- [ ] **Phases 2 and 3**, replaced by [plan_2_local-media-player](docs/plans/plan_2_local-media-player.md): play the music and videos on your phone, in the background too, with a mixed queue, playlists, a Videos tab and picture-in-picture.
- [ ] **Phase 4:** artwork-based colors, shared-element player transition, tablet layouts, an accessibility pass, Android Auto.

[docs/BACKLOG.md](docs/BACKLOG.md) lists every feature that is still missing or only drawn.

### Known limitations

- The bundled `audio.mp3` is about 7 seconds long and stands in for every track, so songs advance quickly.
- Playback stops when the app is closed, and there is no media notification yet.
- Navigation and sign-in aren't restored after the app is closed or ended in the background.
- Likes, saves, follows and settings are kept in memory only.
- There are no automated tests yet.

## Contributing

Contributions are welcome. A good path for a first contribution:

1. Run the app locally (above) and read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/CODEBASE.md](docs/CODEBASE.md).
2. Pick an item from [docs/BACKLOG.md](docs/BACKLOG.md).
3. Follow [CONTRIBUTING.md](CONTRIBUTING.md) for branches, checks and pull requests. If your change affects the architecture, a module's responsibility or a feature, update the matching doc in the same pull request.

## License

This repository doesn't have a license file yet, so default copyright applies. Ask the maintainer before reusing the code.
