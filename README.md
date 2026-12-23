# Offstream

A music and video player for the files on your Android phone, with the look and feel of a streaming app. Built with
**Kotlin** and **Jetpack Compose**. It finds your songs and videos, plays them in the background, and keeps videos going
in a small window or as sound only. Everything stays on the phone: no account, no ads, no internet permission.

Offstream uses its own brand: the name, an orange accent, a generated logo, and self-made demo media. The songs and videos in the screenshots are invented.
It is not affiliated with Spotify and uses none of Spotify's names, logos or artwork.

## Screenshots

| Media access | Home | Search | Your Library |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/onboarding.png" width="200" alt="Asking for media access"> | <img src="docs/screenshots/home.png" width="200" alt="Home"> | <img src="docs/screenshots/search.png" width="200" alt="Search and browse tiles"> | <img src="docs/screenshots/library.png" width="200" alt="Your Library"> |

| Playlist | Artist | Now Playing | Lyrics | Queue |
|:-:|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/playlist.png" width="200" alt="A playlist"> | <img src="docs/screenshots/artist.png" width="200" alt="Artist page"> | <img src="docs/screenshots/now-playing.png" width="200" alt="Now Playing"> | <img src="docs/screenshots/lyrics.png" width="200" alt="Lyrics that follow the song"> | <img src="docs/screenshots/queue.png" width="200" alt="Play queue"> |

| Videos | Video player | Picture-in-picture | Settings |
|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/videos.png" width="200" alt="Videos tab"> | <img src="docs/screenshots/video-player.png" width="200" alt="Video player"> | <img src="docs/screenshots/picture-in-picture.png" width="200" alt="A video in a small window over another app"> | <img src="docs/screenshots/settings.png" width="200" alt="Settings"> |

| Sideways | Tablet |
|:-:|:-:|
| <img src="docs/screenshots/now-playing-sideways.png" width="400" alt="Now Playing on a sideways phone, the cover beside the controls"> | <img src="docs/screenshots/tablet.png" width="400" alt="Home on a tablet, with the tabs at the left"> |

| Editing tags | Home-screen widget |
|:-:|:-:|
| <img src="docs/screenshots/edit-tags.png" width="200" alt="The form for a song's cover, title, artist, album, track number, year and genre"> | <img src="docs/screenshots/widget.png" width="400" alt="The widget with a song's cover, title and buttons"> |

## What's in the app

- **Your files:** songs, albums, artists, genres, folders and videos, with their artwork. New files show up by themselves.
- **Background playback:** media notification, lock-screen and headset controls. The last queue comes back when you return.
- **Without opening the app:** a home-screen widget, Android's resume card, and Android Auto.
- **Video in the background:** picture-in-picture, sound only, or pause. You choose.
- **One queue for songs and videos:** play next, reorder, swipe away, shuffle, repeat, save as playlist.
- **Playlists, likes and history:** all stored on the phone. They find their files again when these were moved, or on a new phone.
- **Your data stays yours:** back up and restore everything in one file, and import and save playlists as `.m3u` and `.m3u8`.
- **Video player:** full screen, gestures for skipping, brightness and volume, speed, audio tracks, subtitles (also from files you pick), and resume.
- **Lyrics:** from `.lrc` files or the song's tags. They follow the song, and you can share lines.
- **Colors from the cover** on album pages and in the players.
- **Every size:** phones upright and sideways, foldables, tablets and split screen.
- **For everyone:** works with TalkBack and with Android's largest text.
- **Edit tags and covers** of songs and whole albums, in the files themselves (MP3, M4A and FLAC).
- **Extras:** sleep timer, playback speed, crossfade, volume leveling, the phone's equalizer, share, delete, and "Open with Offstream".

[docs/FEATURES.md](docs/FEATURES.md) describes how each feature works, and [docs/BACKLOG.md](docs/BACKLOG.md) lists what isn't built yet.

## Run it locally

### Requirements

- Android Studio (a recent stable release that supports AGP 9.3), or just the Android SDK command-line tools with API 37.
- JDK 17. Gradle downloads a matching JDK automatically through the toolchain resolver if you don't have one.
- An emulator or device running Android 8.0 (API 26) or newer.

### Build and install

The Gradle project is in the `Offstream/` folder, not the repository root.

```bash
git clone https://github.com/skystone1000/Android-Offstream.git
cd Android-Offstream/Offstream
./gradlew :app:installDebug
```

Or open the `Offstream/` folder in Android Studio and press **Run**.

Other useful commands, all run from `Offstream/`:

```bash
./gradlew :app:assembleDebug
```

```bash
./gradlew :app:lintDebug
```

```bash
./gradlew :app:testDebugUnitTest
```

The debug APK is written to `Offstream/app/build/outputs/apk/debug/app-debug.apk`. A demo song and video are built in. To
try more on an emulator, copy files to it:

```bash
adb push song.mp3 /sdcard/Music/
```

## Documentation

Read these in order to go from an overview to the details:

| Doc | Read it to learn |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | The system design: layers, the app shell, navigation, the shared player, the data layer, data and control flow, dependencies, and why each key decision was made. |
| [docs/CODEBASE.md](docs/CODEBASE.md) | What every folder and file is responsible for, entry points, build commands, conventions, and where to make common changes. |
| [docs/FEATURES.md](docs/FEATURES.md) | Every user-facing feature, end to end, with the files that implement it. |
| [docs/BACKLOG.md](docs/BACKLOG.md) | Everything still missing. |
| [docs/plans/](docs/plans/) | Numbered plans (`plan_<N>_<feature-slug>.md`). [plan_1_compose-revamp](docs/plans/plan_1_compose-revamp.md) covers the analysis of the original Java app, the Compose migration, design tokens and the phase 0–4 roadmap. [plan_2_local-media-player](docs/plans/plan_2_local-media-player.md) turned Offstream into an on-device music and video player with background video playback. [plan_3_richer-local-library](docs/plans/plan_3_richer-local-library.md) added lyrics, subtitle files, genres, cover colors and volume leveling. [plan_4_beyond-the-app](docs/plans/plan_4_beyond-the-app.md) added Android Auto, the resume card, the home-screen widget and picked subtitle files. |
| [docs/audits/](docs/audits/) | Numbered audits (`audit_<N>_<feature-slug>.md`). None yet. |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Setup, coding guidelines, and how to open a pull request. |
| [CLAUDE.md](CLAUDE.md) | The standing protocol for Claude sessions working in this repo, including how docs are kept in sync. |

### Tech stack at a glance

| Area | Choice |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose (BOM 2026.02.01), Material 3, Material icons |
| Navigation | Navigation 3 (`NavDisplay`), one back stack per tab |
| Playback | Media3 1.11 (ExoPlayer in a `MediaLibraryService`) |
| Media library | MediaStore, indexed in memory |
| Storage | DataStore (JSON through kotlinx-serialization, and preferences) |
| State | `AndroidViewModel` + `StateFlow`, coroutines |
| Fonts | Space Grotesk and Inter as downloadable Google Fonts |
| Build | Gradle 9.5 wrapper, Android Gradle Plugin 9.3, version catalog, JDK 17 toolchain |
| SDK | minSdk 26, compileSdk / targetSdk 37 |

## Roadmap

The details are in [plan_1_compose-revamp](docs/plans/plan_1_compose-revamp.md#5-phased-delivery). In short:

- [x] **Phase 0:** modern build (Gradle 9, AGP 9, Kotlin, version catalog).
- [x] **Phase 1:** Compose UI for every screen, a component library, Navigation 3, a Media3 player and video.
- [x] **Phases 2 and 3**, replaced by [plan_2_local-media-player](docs/plans/plan_2_local-media-player.md): play the music and videos on your phone, in the background too, with a mixed queue, playlists, a Videos tab and picture-in-picture.
- [x] [plan_3_richer-local-library](docs/plans/plan_3_richer-local-library.md): lyrics, subtitle files, genres, cover colors, liked videos and volume leveling, all offline.
- [x] [plan_4_beyond-the-app](docs/plans/plan_4_beyond-the-app.md): Android Auto, Android's resume card, a home-screen widget and picking subtitle files, all offline.
- [x] [plan_5_adaptive-and-accessible](docs/plans/plan_5_adaptive-and-accessible.md): layouts for tablets, foldables and sideways phones, large text and TalkBack, and a mini player that grows into the player.
- [x] [plan_6_crossfade-and-tag-editing](docs/plans/plan_6_crossfade-and-tag-editing.md): songs that fade into each other, and correcting the tags and covers of songs and albums.
- [x] [plan_7_backup-and-move](docs/plans/plan_7_backup-and-move.md): backing up playlists and likes, moving them to a new phone, playlist files, and picture tests of every screen.
- [x] [plan_8_rename-to-offstream](docs/plans/plan_8_rename-to-offstream.md): a name and package of its own. The app was called Musify before.

[docs/BACKLOG.md](docs/BACKLOG.md) lists every feature that is still missing.

### Known limitations

- Tested on Android 16 only so far. It should run on Android 8.0 and newer, but the older versions haven't been tried.
- The picture tests of the screens only run on the emulator they were made on (Medium Phone, Android 16).
- Offstream moves to a new phone by itself only from Android 12 or newer. On older phones, use a backup.

## Contributing

Contributions are welcome. A good path for a first contribution:

1. Run the app locally (above) and read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/CODEBASE.md](docs/CODEBASE.md).
2. Pick an item from [docs/BACKLOG.md](docs/BACKLOG.md).
3. Follow [CONTRIBUTING.md](CONTRIBUTING.md) for branches, checks and pull requests. If your change affects the architecture, a module's responsibility or a feature, update the matching doc in the same pull request.

## License

This repository doesn't have a license file yet, so default copyright applies. Ask the maintainer before reusing the code.
