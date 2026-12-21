---
title: Musify features
last_updated: 2026-12-21
scope: Every user-facing feature of the app as it is implemented today, how each works end to end, and which files implement it. Controls with no behaviour are listed separately.
---

# Musify features

Paths are relative to `Musify/app/src/main/java/com/example/musify/`. "Wiring" means the matching
`entry<Route.…>` block in `MusifyApp.kt`, which connects a screen's callbacks to the `Navigator` and `PlayerViewModel`.

All content is sample data from `data/SampleCatalog.kt`. Every track plays `res/raw/audio.mp3`, which is
about 6 seconds long, so playback moves to the next track quickly.

## Sign-in gate (Welcome)
- **What it does:** shows a tilted collage of covers, the logo and the tagline "Every song. Every mood. Free on Musify.", with **Sign up free**, **Continue with phone number** and **Log in** buttons.
- **How it works:** `MusifyApp` shows `WelcomeScreen` while `navigator.signedIn` is false. All three
  buttons call `Navigator.signIn()`, which opens the Home tab. There is no real authentication, and the
  sign-in state isn't saved, so Welcome appears again on every cold start.
- **Files:** `ui/screens/welcome/WelcomeScreen.kt`, `navigation/Navigator.kt`, `MusifyApp.kt`.

## Tabs, back stacks and the app shell
- **What it does:** the bottom bar has Home, Search and Your Library. Each tab remembers where you were.
  Tapping the active tab returns it to its root. Back pops the current tab, then goes to Home, then leaves
  the app. A mini player and the bottom bar sit over every screen except Now Playing, Queue, Lyrics and Video.
- **How it works:** `Navigator` keeps one `SnapshotStateList<Route>` per `Tab`. `NavDisplay` renders the
  active stack. `AnimatedVisibility(!navigator.top.isFullScreen)` shows or hides the shell. Player routes
  slide up from the bottom, and other screens crossfade. A `BackHandler` at a non-Home tab root returns to Home.
- **Files:** `navigation/Navigator.kt`, `MusifyApp.kt`, `ui/components/Shell.kt` (`MusifyBottomBar`, `MiniPlayer`).

## Home
- **What it does:**
  - A header with the profile avatar, filter chips (All, Music, Podcasts), a Videos button and a notifications button.
  - A greeting based on the time of day: "Good morning" (5–11), "Good afternoon" (12–17), otherwise "Good evening".
  - An 8-tile quick-pick grid, then "Jump back in" (with **Show all**), "Made for you" and "Popular artists" shelves.
- **How it works:**
  - Tiles and shelves read `repository.quickPicks`, `jumpBackIn`, `madeForYou` and `popularArtists`.
  - Tapping a tile or card calls `onOpenCollection(id)` or `onOpenArtist(id)`, which push `Route.Collection` or `Route.Artist`.
  - **Show all** selects the Library tab, and the Videos button pushes `Route.Video`.
  - The **Podcasts** chip shows a "No podcasts yet" message. **Music** shows the same content as **All**.
- **Files:** `ui/screens/home/HomeScreen.kt`. Components come from `Cards.kt`, `Chips.kt` and `TopBars.kt`.

## Search and browse
- **What it does:** the Search tab shows a search bar, two "Start browsing" tiles (Music, Podcasts) and
  eight "Browse all" category tiles. Tapping the bar opens the search results screen with the keyboard up.
- **How it works:** the search bar calls `onOpenSearch("")`, which pushes `Route.SearchResults()`.
  Category tiles call `onOpenCategory(index)`, and the wiring opens a collection from
  `madeForYou + jumpBackIn + quickPicks`, picked by `index % size`. Tiles are not genre-filtered pages.
- **Files:** `ui/screens/search/SearchScreen.kt`, `ui/components/SearchField.kt` (`SearchLauncher`), `ui/components/Cards.kt` (`CategoryTile`).

## Search results
- **What it does:**
  - A live search field with a clear button, and filter chips: Top, Songs, Artists, Albums, Playlists.
  - With **Top**, it shows a top-result artist card with a play button, up to 5 songs, matching artists, and albums and playlists.
  - It shows empty states for a blank query ("Play what you love") and for no matches.
- **How it works:**
  - `SampleMusicRepository.search(query)` does a case-insensitive `contains` over artist names, track titles and artist names, album titles and owners, and playlist titles.
  - The top result is the first artist whose name starts with the query, or failing that the first artist.
  - Tapping a song plays the visible song list from that song, with context "Playing from search".
  - The top-result play button plays that artist's popular tracks.
  - Artists and collections push their pages.
- **Files:** `ui/screens/search/SearchResultsScreen.kt`, `data/MusicRepository.kt` (`search`, `SearchResults`).

## Your Library
- **What it does:**
  - Lists 10 saved items: playlists, albums and artists.
  - Filter chips (Playlists, Artists, Albums, Downloaded) can be toggled off again.
  - A sort toggle switches between Recents (pinned first) and Alphabetical, and a list/grid switch changes the layout (3 columns in grid).
  - Rows show pin and download marks, and the playlist that's currently playing is highlighted.
  - A search icon opens search, and the avatar opens Profile.
- **How it works:** `repository.library` (`SampleCatalog.library`) is filtered and sorted in the screen.
  Filter, sort and grid state use `rememberSaveable`. The wiring passes `currentCollectionId` by matching
  `player.contextTitle` to a library item's title. The search icon opens the global search results
  screen; it doesn't search only the library.
- **Files:** `ui/screens/library/LibraryScreen.kt`, `ui/components/Rows.kt` (`LibraryRow`), `ui/components/Cards.kt` (`MediaCard`).

## Playlist and album pages
- **What it does:**
  - A header tinted with the cover color, with a large cover, title, description, owner and a meta line.
    For albums the meta line shows the year, song count and length; for playlists it shows saves and length.
  - A save heart, download and more buttons, a shuffle toggle, and a big play/pause button.
  - The track list: albums show track numbers, and playlists show art.
- **How it works:**
  - `CollectionScreen` gets the `MediaCollection` from `repository.collection(id)`. An unknown id pops the route.
  - Play calls `onPlay(tracks, 0, shuffle)`, which becomes `PlayerViewModel.play(..., "Playing from playlist|album", title, shuffle)`.
    If this collection is already the playing context, play toggles play/pause instead.
  - Tapping a row plays from that row.
  - The `…` on a row opens the track's first artist.
  - The save heart is local UI state. It starts filled for Liked Songs and playlists owned by "You", and isn't saved.
- **Files:** `ui/screens/collection/CollectionScreen.kt`, `ui/components/Rows.kt` (`TrackRow`), `ui/components/Buttons.kt`.

## Artist pages
- **What it does:**
  - A full-width hero in the artist's color with a large name, monthly listeners, and a **Follow/Following** toggle.
  - Shuffle and play buttons.
  - The 5 most-played tracks, numbered with play counts, and a "Discography" shelf of the artist's albums.
- **How it works:** `repository.popularTracks(id)` returns the artist's tracks sorted by `plays` (top 5).
  `repository.discography(id)` returns the albums with that `artistId`. Play and rows call
  `PlayerViewModel.play(..., "Playing from artist", name, shuffle)`. Follow is local UI state.
- **Files:** `ui/screens/artist/ArtistScreen.kt`.

## Playback and the mini player
- **What it does:**
  - A mini player above the bottom bar shows the current track on a dark tint of its color, with play/pause and a progress line.
  - Tapping it opens Now Playing.
  - Playback pauses when another app takes audio focus or when headphones are unplugged.
- **How it works:** one `PlayerViewModel` (Media3 ExoPlayer) is shared by every screen. `PlayerState`
  is rebuilt on each player event, and `positionMs` is refreshed every 500 ms while playing. The current
  track's rows show an accent title and animated `EqualizerBars`.
- **Files:** `player/PlayerViewModel.kt`, `ui/components/Shell.kt` (`MiniPlayer`), `ui/components/Rows.kt` (`EqualizerBars`).

## Now Playing
- **What it does:**
  - The header reads "PLAYING FROM …" with the context title.
  - Large art, the title, and the artist name, which you can tap to open the artist.
  - A like heart.
  - A seek bar you can tap or drag, with elapsed and remaining time.
  - Shuffle, previous, play/pause, next and repeat (off → all → one, with an active dot).
  - A queue button, and a lyrics card showing the current and next lines (tap it to open Lyrics).
- **How it works:**
  - Controls call the `PlayerActions` built in `MusifyApp`, which map to `PlayerViewModel` methods.
  - Previous uses ExoPlayer's `seekToPrevious` (restart the track or go to the previous one).
  - Like toggles the current track id in `likedTrackIds` (in memory only).
  - The seek bar also supports TalkBack's `setProgress`.
- **Files:** `ui/screens/player/NowPlayingScreen.kt`, `ui/components/PlayerControls.kt`, `player/PlayerViewModel.kt`.

## Queue
- **What it does:**
  - Shows "Now playing", then "Next from: <context>" in actual play order (respects shuffle).
  - A **Clear queue** button, and full transport controls at the bottom.
  - Tapping an upcoming track jumps to it, and tapping the current row toggles play.
- **How it works:** `PlayerState.upNext` is computed from the ExoPlayer timeline's next-window order.
  `skipTo(track)` seeks to that track's position in the queue. `clearUpNext()` removes every media item
  except the current one.
- **Files:** `ui/screens/player/QueueScreen.kt`, `player/PlayerViewModel.kt` (`upNextIndices`, `skipTo`, `clearUpNext`).

## Synced lyrics
- **What it does:** a full-screen view tinted with the track's color. Lines turn white as they're sung,
  and the list scrolls to keep the current line in view. Tapping a line seeks to it. A seek bar and
  play/pause sit at the bottom.
- **How it works:** `repository.lyrics(trackId)` returns the sample lyrics (the same for every track).
  `fittedTo(durationMs)` scales the timestamps down when the track is shorter than the lyrics.
  `currentLineIndex(positionMs)` picks the highlighted line, and `LaunchedEffect(current)` scrolls to it.
- **Files:** `ui/screens/player/LyricsScreen.kt`, `ui/screens/player/NowPlayingScreen.kt` (`fittedTo`, `currentLineIndex`, `LyricsCard`).

## Video
- **What it does:**
  - Plays the bundled clip in a 16:9 player.
  - Tap the video to show or hide the controls: back 10 s, play/pause, forward 10 s, time, a seek bar and mute. The controls hide 3 s after playback starts.
  - Below the player are the title, Like/Share/Save pills and an "Up next" list of 4 videos.
  - Starting the video pauses music.
- **How it works:** `VideoScreen` creates its own ExoPlayer for `res/raw/birds.mp4`, shows it in a
  Media3 `PlayerView` (`useController = false`), and releases it when the screen leaves. Play calls
  `onStart`, and the wiring pauses `PlayerViewModel` if it is playing. Opened from the Videos button on Home.
- **Files:** `ui/screens/video/VideoScreen.kt`, `MusifyApp.kt`.

## Profile and settings
- **What it does:**
  - A profile header (avatar, "Sam Rivera", follower counts) with Edit profile and share.
  - A settings list: Audio quality, Normalize volume (switch), Offline mode (switch), Devices, Notifications, Storage.
  - A **Log out** button and the version line "Musify 2.0.0".
  - Opened from the avatar on the Home, Search and Library headers.
- **How it works:** the two switches are local `rememberSaveable` state and change nothing else. **Log out**
  calls `Navigator.signOut()`, which resets every tab's stack and shows Welcome. Music keeps playing.
- **Files:** `ui/screens/profile/ProfileScreen.kt`, `navigation/Navigator.kt`.

## Not implemented yet

These controls are drawn but do nothing when tapped, because their handler is `{}` or they aren't clickable:

| Screen | Controls |
|---|---|
| Home | Notifications ("What's new") |
| Library | Create playlist (`+`) |
| Playlist / album | Download, More options |
| Artist | More options; the `…` on Popular rows |
| Search results | The `…` on song rows |
| Now Playing | More options, Connect to a device, Share |
| Mini player | Connect to a device |
| Queue | The drag handle (reordering isn't implemented) |
| Lyrics | Share lyrics |
| Video | Cast to a device, Like / Share / Save pills, tapping an "Up next" video |
| Profile | Edit profile, Share profile, and the Audio quality, Devices, Notifications and Storage rows |

Also missing: background playback with a media notification, saving any state between launches,
accounts, real catalog content and artwork, and downloads. See
[plans/plan_1_compose-revamp.md](plans/plan_1_compose-revamp.md) §5 for when each is planned.
