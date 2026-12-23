---
title: Offstream features
last_updated: 2026-12-24
scope: Every user-facing feature of the app as it is implemented today, how each works end to end, and which files implement it. What isn't built is in BACKLOG.md.
---

# Offstream features

Paths are relative to `Offstream/app/src/main/java/com/skystone1000/offstream/`. "Wiring" means the matching
`page<Route.…>` or `entry<Route.…>` block in `OffstreamApp.kt`, which connects a screen's callbacks to the `Navigator`, `PlayerViewModel` and user data.

## Access to your media (onboarding)
- **What it does:** on the first start, asks for access to the music and videos on the phone. After access was turned
  down for good, the button opens the system settings instead. With only part of the access the app opens
  too: a banner on Home offers to allow music, and one on Videos to allow videos or, when only some were picked (Android 14+), to pick more.
- **How it works:** `mediaAccess()` turns the granted permissions into `Full`, `AudioOnly`, `VideoOnly`,
  `PartialVideo` or `None`. `OffstreamApp` shows `OnboardingScreen` for `None`. Access is checked again each time the app comes to the front.
- **Files:** `media/MediaAccess.kt`, `ui/screens/onboarding/OnboardingScreen.kt`, `ui/components/Banner.kt`.

## Finding songs and videos
- **What it does:** lists every song and video on the phone with its artwork, and notices new, changed and deleted
  files by itself. A demo song and a demo video are always there, in a folder called **Demo**.
- **How it works:** `LocalMediaLibrary` scans MediaStore and builds a `MediaIndex`. Files without tags get their file
  name as title, and "Unknown artist" and "Unknown album". Songs shorter than 30 s are left out by default.
- **Files:** `media/`, `data/DemoMedia.kt`, `data/LocalMusicRepository.kt`.

## Tabs, back stacks and the app shell
- **What it does:** the tabs are Home, Search, Videos and Your Library, at the bottom, or at the left in a wide window. Each tab remembers where you were.
  Tapping the active tab returns it to its root. Back pops the current tab, then goes to Home, then leaves the app.
  After Android closed the app in the background, it opens again on the same tab and page, with the player in the mini player.
  The mini player and the tabs sit over every screen except the player screens. Tapping the mini player makes it grow into Now
  Playing, its cover with it, and closing Now Playing shrinks it back. During a back gesture both follow the finger.
- **Files:** `navigation/Navigator.kt`, `NavigatorState.kt`, `OffstreamApp.kt`, `ui/components/Shell.kt`.

## Tablets, foldables and sideways phones
- **What it does:** from 600 dp of width the tabs move to a bar on the left, lists get more columns, and album, playlist and folder
  pages put the cover beside the title. In a window that is also wider than high, Now Playing puts the cover beside the controls, and
  "Allow access" its pictures beside the text. The video player shows the details beside the picture on a tablet; on a sideways phone the picture fills the screen.
  Queue, Lyrics and Settings stay one centered column. Turning the phone or resizing the window doesn't interrupt a song or video.
- **How it works:** the rules look at the window, so split screen follows them too.
- **Files:** `ui/layout/WindowLayout.kt`, `ui/components/Shell.kt` (`OffstreamSideBar`, `ShellLayout`), and the screens themselves.

## Large text and TalkBack
- **What it does:** every page and sheet stays usable with Android's largest text, 200 %: rows and buttons grow, titles wrap, and pages
  scroll. The names of the tabs grow by at most 30 %, so that all four fit. Everything that can be tapped takes at least 48 dp.
- **With TalkBack:** everything has a name, a role and its state (playing, liked, shuffle, repeat, selected). Cards are read as a whole.
  Queue and playlist rows can be moved with "Move up" and "Move down" from TalkBack's actions. Pages, Queue and Lyrics end above the bars and controls instead of running
  on behind them, so nothing is skipped. The controls of a video stay instead of hiding after 3 s. The seek bar is read every
  10 s, not every second, and "No results" is read when it appears.
- **Known limit:** when a page closes, TalkBack goes on at the start of the page below, not at the item that opened it.
- **Files:** `ui/components/ScreenReader.kt`, `Shell.kt` (`ShellPage`), `PlayerControls.kt` (`spokenPosition`), `Cards.kt` (`readAs`), `ui/screens/video/VideoArea.kt`.

## Home
- **What it does:** a greeting by time of day, quick picks (Liked, then recently played and added), and the
  shelves Recently played, Recently added, Your top artists and Recent videos. The All, Music and Videos chips choose
  what is shown. On a phone with large text there is one quick pick per row, so that long words stay whole. A phone without media
  shows a card with **Rescan** and the demo pair.
- **How it works:** the shelves come from `LocalMusicRepository`. Top artists are ranked by your own play counts.
- **Files:** `ui/screens/home/HomeScreen.kt`, `ui/components/Cards.kt`.

## Search and browse
- **What it does:** seven tiles open all songs, albums, artists, genres, folders, playlists and the Videos tab. The search bar
  finds songs, artists, albums, playlists and videos as you type, with filter chips.
- **How it works:** `MediaIndex.search` looks for the text in titles and names, ignoring case. The song list and the
  search results play from the tapped song on. Genres come from the files' own tags; a song tagged with several is in each of them.
- **Files:** `ui/screens/search/`, `ui/screens/browse/BrowseScreen.kt`, `media/MediaIndex.kt`, `media/Genres.kt`.

## Your Library
- **What it does:** Liked, your playlists, every album, artist and folder, and the genres you saved, with filters, sorting (Recents or
  Alphabetical) and a list or grid. Saved and followed items are pinned at the top. **+** creates a playlist.
- **Files:** `ui/screens/library/LibraryScreen.kt`, `data/LocalMusicRepository.kt` (`library`).

## Albums, playlists, folders, genres and artists
- **What it does:** play, shuffle, save (artists: follow), and `…` for Play next, Add to queue and Add to playlist.
  Albums show track numbers. Artist pages show the most played songs and the albums.
- **How it works:** pages are looked up by id. If one goes away, its page closes.
- **Files:** `ui/screens/collection/CollectionScreen.kt`, `ui/screens/artist/ArtistScreen.kt`.

## Liked songs and videos
- **What it does:** the heart in Now Playing, **Like** under a video, and **Like** in the `…` menu of a song or video put it in the
  playlist **Liked**. Files opened from another app can't be liked unless they are in the library.
- **Files:** `userdata/UserDataOps.kt` (`toggleLike`), `ui/components/Sheets.kt`, `ui/screens/video/VideoPlayerScreen.kt`.

## Colors from the cover
- **What it does:** album, playlist, folder and genre pages, the mini player, Now Playing, Lyrics and the video player take their
  background from the cover, made dark enough to read text on. Items without a cover use a color of the app's palette.
- **How it works:** `ArtworkLoader.color` picks the most common vibrant color, else the most common one. `readableBackdrop`
  darkens it to a contrast of 7:1 with the text, and `rememberBackdrop` fades from one color to the next.
- **Files:** `ui/theme/ArtColor.kt`, `media/ArtworkLoader.kt`.

## Playlists
- **What it does:** create, rename and delete playlists, add songs and videos (nothing is added twice), remove them,
  and drag them into order. The queue can be saved as a playlist.
- **How it works:** each change is a function in `UserDataOps.kt`. Files that can't be found right now are left out of the list but keep their place.
- **Missing songs:** a playlist, or Liked, whose files aren't on the phone says "3 songs aren't on this phone", and its `…` menu can remove them, after a
  question. They come back by themselves with their files, also after a file was moved, renamed with the same id, or got a new id. Hidden songs, and files that Offstream has no access to, don't count as missing.
- **Playlist files:** Settings, "Import playlists" lists the `.m3u` and `.m3u8` files on the phone, and can open others. Each becomes a playlist with the file's name, and Offstream says how many songs weren't found, and how many the settings hide.
  "Save as a file" in the `…` menu of a playlist, or of Liked, writes an `.m3u8` file for other players, without the songs that aren't on the phone.
- **Files:** `userdata/` (`StoredFiles.kt` finds files again), `ui/components/Sheets.kt`, `MissingSongs.kt`, `ImportPlaylistsSheet.kt`, `PlaylistFiles.kt`, `media/M3u.kt`, `PlaylistDialogs.kt`, `Reorder.kt`, `OffstreamSheets.kt`.

## Playback in the background
- **What it does:** music keeps playing with the app closed, with a media notification, lock-screen controls and
  headset buttons. It pauses for calls and when headphones are unplugged. A file that can't be played is skipped with
  a message. Opening the app again brings back the last queue, paused where it was and in the same shuffled order; a headset's play button resumes it
  without opening the app, and so does the card Android keeps in the fully opened Quick Settings. A queue that had finished starts over.
- **How it works:** `PlaybackService` owns the player. The mini player and player screens are driven by `PlayerViewModel` through a `MediaController`.
- **Files:** `playback/`, `player/PlayerViewModel.kt`, `ui/components/Shell.kt` (`MiniPlayer`).

## Home-screen widget
- **What it does:** shows the current song or video with its cover and buttons for play, pause and next. Made taller, it also has
  a button for the previous item. After Offstream was closed it shows the last queue, and play goes on with it without opening the app.
  A tap anywhere else opens Offstream. Before anything was played it says "Tap to choose music".
- **How it works:** `PlaybackService` puts what is playing in `AppContainer.nowPlaying`, and `AppContainer` draws the widget
  again when that or the library changes. Without media access, the play button opens Offstream. The other buttons go through the widget itself to the running player.
- **Files:** `widget/PlayerWidget.kt`, `widget/WidgetState.kt`, `res/layout/widget_*.xml`, `res/xml/player_widget.xml`.

## Android Auto
- **What it does:** Offstream is a media app in Android Auto. It has four tabs: Home (all songs, then the quick picks), Playlists,
  Albums and Artists. A tap on a song plays it with the rest of its list. Search works too, also by voice.
  On the phone, an assistant can also ask Offstream to play something. Videos and empty playlists aren't listed. Offstream, Android itself, Android Auto and apps you gave access to notifications (such as a watch's) can read these lists; other apps can't connect.
- **How it works:** the car reads `BrowseTree` through `PlaybackService`, and covers through `ArtworkProvider`. It works without
  opening Offstream first, but needs the media access. It was checked with an automated test, not in a car yet. Known limits: a car that asks for a whole list at once gets very long ones cut short, and a car with its own Android system, without Android Auto, shows no covers.
- **Files:** `playback/BrowseTree.kt`, `playback/BrowseAccess.kt`, `playback/PlaybackService.kt`, `media/ArtworkProvider.kt`, `media/LibraryAccess.kt`.

## Now Playing
- **What it does:** artwork, title, artist (tap to open), like, seek bar, shuffle, previous, play, next, repeat, and
  the queue. There is one shuffle setting: it stays on when you play something else, and the shuffle button on album, playlist, folder and artist pages is the same one. `…` has the sleep timer (15 to 60 minutes, or end of track), the speed (0.5× to 2×), the phone's
  equalizer if it has one, and the song options.
- **Files:** `ui/screens/player/NowPlayingScreen.kt`, `ui/components/Sheets.kt` (`PlayerSheet`).

## Lyrics
- **What it does:** a song with lyrics has a card on Now Playing that opens them in full. Lyrics with times follow the song, and
  a tap on a line jumps there. Without times they are shown as plain text. The share button sends up to 5 lines in a row.
- **How it works:** `LyricsLoader` reads them when a player screen needs them: first the `.lrc` file with the song's name in the
  same folder, then the song's own tags. A file that is gone or damaged only means no lyrics. A new or edited `.lrc` file is
  noticed at the next scan (at the start of the app, or with **Scan now** in Settings).
- **Files:** `data/Lyrics.kt`, `media/LyricsLoader.kt`, `media/Tags.kt`, `ui/screens/player/LyricsScreen.kt`, `ui/components/ShareLyricsSheet.kt`.

## Volume leveling
- **What it does:** "Level the volume" in Settings plays loud songs quieter, using the ReplayGain tags in the files. It is off by
  default, never makes a song louder, and leaves videos and songs without tags alone.
- **How it works:** `CrossfadeSink` reads the gain from the song's tags and makes its sound quieter on the way to the output.
- **Files:** `playback/CrossfadeSink.kt`, `playback/VolumeControl.kt` (`levelGain`), `media/Tags.kt` (`replayGainDb`).

## Crossfade
- **What it does:** "Crossfade" in Settings fades each song into the next over 3, 6 or 12 seconds. It is off by default. Songs that
  follow each other on the same album, also from one disc to the next, play on without a fade or a gap, and videos never fade. Short songs get a shorter fade, at
  most half of the song. When the fade starts, the app already shows the next song.
- **How it works:** the player's own output mixes the end of one song with the start of the next. Skipping, or stopping at the end
  of a song with the sleep timer, doesn't fade. A new choice counts from the next song on.
- **Files:** `playback/CrossfadeSink.kt`, `playback/Crossfade.kt` (`fadeMs`: which songs fade), `playback/Pcm.kt`.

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
  - Speed, mute, picture size (Fit, Fill, Zoom), full screen, audio tracks and subtitles.
  - Resumes where you left off, unless that is turned off. Below the picture: Like, Add to playlist, Share, what's next, and more from the folder.
- **Subtitle files:** an `.srt` file next to a video can be picked like the subtitles inside it, when its name is the video's, with or
  without a language (`film.srt`, `film.es.srt`). It is found during a scan. Android 16 doesn't show `.vtt`, `.ass` and `.ssa` files to apps.
- **Adding a subtitle file:** "Add a subtitle file…" under "Audio and subtitles" opens Android's file picker in the video's folder.
  Any `.srt`, `.vtt`, `.ass` or `.ssa` file works. The video goes on where it was with the new subtitles, and remembers the file: up to 5
  per video, the newest first. The ✕ takes one off the video without deleting the file. Videos opened from another app can't keep any.
- **Files:** `ui/screens/video/` (`SubtitlePicker.kt`, `TracksSheet.kt`), `playback/VideoQueue.kt`, `media/Sidecars.kt`, `player/PlayerViewModel.kt` (`addSubtitle`).

## Video in the background
- **What it does:** when you leave a playing video, it shrinks to a small window (picture-in-picture), goes on as
  sound, or pauses, as chosen in Settings. Closing the small window keeps the sound. "Play the sound only" in a video's options starts it as sound.
- **How it works:** `backgroundAction()` decides when the screen stops being visible. The service keeps the same
  player going and only the picture is switched off. If a song follows in the small window, it shows its cover.
- **Files:** `ui/screens/video/VideoPolicies.kt`, `VideoPlayerScreen.kt`, `ui/pip/Pip.kt`, `MainActivity.kt`.

## Share, delete, and open with Offstream
- **What it does:** `…` shares a song or video, or deletes it from the phone after Android's own confirmation
  (Android 11+). Other apps can open audio and video files with Offstream, even before it has access to your media. If the
  file is in the library, it plays as that song or video.
- **How it works:** a deleted file is also removed from the queue, playlists and likes. Files from other apps are kept
  out of the history, likes, playlists and the saved queue, because Offstream can't open them again later.
- **Files:** `DeviceActions.kt`, `media/ExternalMedia.kt`, `MainActivity.kt`.

## Editing tags and covers
- **What it does:** "Edit" in the `…` menu of a song changes its title, artist, album, track number, year, genre and cover. For an album it changes the name, year, genre and cover
  of all its songs, also of those that Offstream hides because they are short or in a hidden folder. The form says how many. Android asks before each edit. The changes are in the files themselves, so other apps see them too. It works for MP3, M4A and FLAC files on Android 11 and newer; other
  songs have no "Edit", and an album only has it when all its songs can be edited.
- **How it works:** only what was changed is written, and the sound stays the same to the byte. A song that is playing goes on at the same place. Likes, playlists and play
  counts stay with the song, and a renamed album stays saved. Covers come from Android's photo picker, which needs no permission, and are saved as a square of at most 1000 pixels.
  Offstream keeps a copy of each song until the new file is written and checked. If that was interrupted, it offers to restore the song at the next start, and after a "Not now" again after the next edit. A file with tags that
  Offstream doesn't fully understand is left as it is, with a message. "Remove cover" only shows for a cover in the file itself, not for a picture that lies in the song's folder.
- **Files:** `EditTags.kt`, `ui/components/EditTagsSheet.kt`, `TagForm.kt`, `media/tags/`.

## Settings
- **What it does:** rescan, hide short audio (off, 30 s, 1 min), hide folders, open the equalizer, level the volume, crossfade, choose what happens
  when you leave a video, turn resuming on or off, see the version, and read the privacy policy. The gear on every tab opens it.
- **Privacy policy:** the row under "About" opens the policy's page on GitHub in the browser. Reading it needs a connection; Offstream itself still has no internet permission. Without an app that can open the page, a message says so.
- **Files:** `ui/screens/settings/SettingsScreen.kt`, `settings/Settings.kt`, `DeviceActions.kt` (`openPage`, `PRIVACY_POLICY_URL`).

## Backup and a new phone
- **What it does:** Settings, "Your data", **Back up** saves playlists, likes, saved albums and artists, play counts, recently played, places in videos and the settings in one file, wherever you
  choose. **Restore** opens such a file, says what is in it and how many of its songs aren't on this phone, and adds it to what you have. Nothing is deleted, and only the settings are replaced. The songs themselves aren't in it. A backup from Musify, the app's old name, can be restored too. When you set up a new phone
  from this one (Android 12 or newer on both), the same data moves by itself. Songs you copy later show up in their playlists.
- **How it works:** the backup knows each song's folder, name, title, artist and length, and finds it on the other phone by these. Subtitle files you picked and the last queue
  don't come along. Nothing goes to Google's cloud backup.
- **Files:** `BackupActions.kt`, `userdata/Backup.kt`, `StoredFiles.kt`, `res/xml/data_extraction_rules.xml`.

## Not implemented yet

[BACKLOG.md](BACKLOG.md) lists what is still missing.
