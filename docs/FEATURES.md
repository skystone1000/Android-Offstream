---
title: Musify features
last_updated: 2026-12-22
scope: Every user-facing feature of the app as it is implemented today, how each works end to end, and which files implement it. What isn't built is in BACKLOG.md.
---

# Musify features

Paths are relative to `Musify/app/src/main/java/com/example/musify/`. "Wiring" means the matching
`entry<Route.…>` block in `MusifyApp.kt`, which connects a screen's callbacks to the `Navigator`, `PlayerViewModel` and user data.

## Access to your media (onboarding)
- **What it does:** on the first start, asks for access to the music and videos on the phone. After access was turned
  down for good, the button opens the system settings instead. With only part of the access the app opens
  too: a banner on Home offers to allow music, and one on Videos to allow videos or, when only some were picked (Android 14+), to pick more.
- **How it works:** `mediaAccess()` turns the granted permissions into `Full`, `AudioOnly`, `VideoOnly`,
  `PartialVideo` or `None`. `MusifyApp` shows `OnboardingScreen` for `None`. Access is checked again each time the app comes to the front.
- **Files:** `media/MediaAccess.kt`, `ui/screens/onboarding/OnboardingScreen.kt`, `ui/components/Banner.kt`.

## Finding songs and videos
- **What it does:** lists every song and video on the phone with its artwork, and notices new, changed and deleted
  files by itself. A demo song and a demo video are always there, in a folder called **Demo**.
- **How it works:** `LocalMediaLibrary` scans MediaStore and builds a `MediaIndex`. Files without tags get their file
  name as title, and "Unknown artist" and "Unknown album". Songs shorter than 30 s are left out by default.
- **Files:** `media/`, `data/DemoMedia.kt`, `data/LocalMusicRepository.kt`.

## Tabs, back stacks and the app shell
- **What it does:** the bottom bar has Home, Search, Videos and Your Library. Each tab remembers where you were.
  Tapping the active tab returns it to its root. Back pops the current tab, then goes to Home, then leaves the app.
  The mini player and bottom bar sit over every screen except the player screens.
- **Files:** `navigation/Navigator.kt`, `MusifyApp.kt`, `ui/components/Shell.kt`.

## Home
- **What it does:** a greeting by time of day, quick picks (Liked Songs, then recently played and added), and the
  shelves Recently played, Recently added, Your top artists and Recent videos. The All, Music and Videos chips choose
  what is shown. A phone without media shows a card with **Rescan** and the demo pair.
- **How it works:** the shelves come from `LocalMusicRepository`. Top artists are ranked by your own play counts.
- **Files:** `ui/screens/home/HomeScreen.kt`, `ui/components/Cards.kt`.

## Search and browse
- **What it does:** six tiles open all songs, albums, artists, folders, playlists and the Videos tab. The search bar
  finds songs, artists, albums, playlists and videos as you type, with filter chips.
- **How it works:** `MediaIndex.search` looks for the text in titles and names, ignoring case. The song list and the
  search results play from the tapped song on.
- **Files:** `ui/screens/search/`, `ui/screens/browse/BrowseScreen.kt`, `media/MediaIndex.kt`.

## Your Library
- **What it does:** Liked Songs, your playlists, and every album, artist and folder, with filters, sorting (Recents or
  Alphabetical) and a list or grid. Saved and followed items are pinned at the top. **+** creates a playlist.
- **Files:** `ui/screens/library/LibraryScreen.kt`, `data/LocalMusicRepository.kt` (`library`).

## Albums, playlists, folders and artists
- **What it does:** play, shuffle, save (artists: follow), and `…` for Play next, Add to queue and Add to playlist.
  Albums show track numbers. Artist pages show the most played songs and the albums.
- **How it works:** pages are looked up by id. If one goes away, its page closes.
- **Files:** `ui/screens/collection/CollectionScreen.kt`, `ui/screens/artist/ArtistScreen.kt`.

## Playlists
- **What it does:** create, rename and delete playlists, add songs and videos (nothing is added twice), remove them,
  and drag them into order. The queue can be saved as a playlist.
- **How it works:** each change is a function in `UserDataOps.kt`. Files that can't be found right now are left out of the list but keep their place.
- **Files:** `userdata/`, `ui/components/Sheets.kt`, `PlaylistDialogs.kt`, `Reorder.kt`, `MusifySheets.kt`.

## Playback in the background
- **What it does:** music keeps playing with the app closed, with a media notification, lock-screen controls and
  headset buttons. It pauses for calls and when headphones are unplugged. A file that can't be played is skipped with
  a message. Opening the app again brings back the last queue, paused where it was and in the same shuffled order; a headset's play button resumes it
  without opening the app.
- **How it works:** `PlaybackService` owns the player. The mini player and player screens are driven by `PlayerViewModel` through a `MediaController`.
- **Files:** `playback/`, `player/PlayerViewModel.kt`, `ui/components/Shell.kt` (`MiniPlayer`).

## Now Playing
- **What it does:** artwork, title, artist (tap to open), like, seek bar, shuffle, previous, play, next, repeat, and
  the queue. There is one shuffle setting: it stays on when you play something else, and the shuffle button on album, playlist, folder and artist pages is the same one. `…` has the sleep timer (15 to 60 minutes, or end of track), the speed (0.5× to 2×), the phone's
  equalizer if it has one, and the song options.
- **Files:** `ui/screens/player/NowPlayingScreen.kt`, `ui/components/Sheets.kt` (`PlayerSheet`).

## Queue
- **What it does:** shows what is playing and what comes next, in play order. Drag to reorder, swipe to remove, tap
  to jump, clear, or save as a playlist. Songs and videos can be mixed, and the same song can be in it twice.
- **How it works:** "Play next" goes right after the current item, with shuffle on too (`QueueShuffleOrder`).
- **Files:** `ui/screens/player/QueueScreen.kt`, `playback/QueueShuffleOrder.kt`, `player/PlayerViewModel.kt`.

## Videos tab
- **What it does:** every video by folder, sorted by date added, name, duration or size, as a grid or a list. An
  orange line shows how far you watched. In the grid, a long press opens the options.
- **Files:** `ui/screens/videos/VideosScreen.kt`, `ui/components/VideoItems.kt`.

## Video player
- **What it does:**
  - Plays the video now and keeps the queue: the video goes in after the current item, and the queue goes on after it.
  - Tap for controls, double-tap a side to skip 10 s, drag up and down for brightness (left) and volume (right).
  - Speed, mute, picture size (Fit, Fill, Zoom), full screen, and audio tracks and subtitles if the file has them.
  - Resumes where you left off, unless that is turned off. Below the picture: Add to playlist, Share, what's next, and more from the folder.
- **Files:** `ui/screens/video/`, `playback/VideoQueue.kt`.

## Video in the background
- **What it does:** when you leave a playing video, it shrinks to a small window (picture-in-picture), goes on as
  sound, or pauses, as chosen in Settings. Closing the small window keeps the sound. "Play the sound only" in a video's options starts it as sound.
- **How it works:** `backgroundAction()` decides when the screen stops being visible. The service keeps the same
  player going and only the picture is switched off. If a song follows in the small window, it shows its cover.
- **Files:** `ui/screens/video/VideoPolicies.kt`, `VideoPlayerScreen.kt`, `ui/pip/Pip.kt`, `MainActivity.kt`.

## Share, delete, and open with Musify
- **What it does:** `…` shares a song or video, or deletes it from the phone after Android's own confirmation
  (Android 11+). Other apps can open audio and video files with Musify, even before it has access to your media.
- **How it works:** a deleted file is also removed from the queue, playlists and likes. Files from other apps are kept
  out of the history, likes, playlists and the saved queue, because Musify can't open them again later.
- **Files:** `DeviceActions.kt`, `media/ExternalMedia.kt`, `MainActivity.kt`.

## Settings
- **What it does:** rescan, hide short audio (off, 30 s, 1 min), hide folders, open the equalizer, choose what happens
  when you leave a video, turn resuming on or off, and see the version. The gear on every tab opens it.
- **Files:** `ui/screens/settings/SettingsScreen.kt`, `settings/Settings.kt`.

## Not implemented yet

[BACKLOG.md](BACKLOG.md) lists what is still missing. The synced lyrics screen exists, but nothing opens it until songs have lyrics (B-14).
