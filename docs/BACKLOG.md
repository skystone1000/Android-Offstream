---
title: Musify backlog
last_updated: 2026-12-22
scope: Every feature, screen and control that is missing, faked or only drawn in the app today, split into what no plan covers yet and what plan_2 will finish. Checked against the code on 2026-12-22.
---

# Musify backlog

Two lists:

- **[Left to build](#left-to-build):** nothing covers these yet. They still need a plan.
- **[Covered by plan_2](#covered-by-plan_2):** missing or fake today, and finished or replaced by
  [plan_2_local-media-player](plans/plan_2_local-media-player.md). The task number says where.

**Keeping it current:** when a row is built, delete it here and describe the feature in [FEATURES.md](FEATURES.md).
When you draw a control that does nothing yet, add a row. Ids are never reused.

## Left to build

### Accounts and profile
These all need an account system (a backend or Firebase Auth) and the `INTERNET` permission, which plan_2 rules out.

| Id | Feature | Today | After plan_2 |
|---|---|---|---|
| B-01 | **Sign up, continue with phone number, log in** | The Welcome screen's three buttons all just open the app. Nothing is checked or saved. | The Welcome screen is replaced by the media-access screen (D4). The Welcome design stays in the canvas (`Main.dc.html`), and the code stays in git (`5f2192a`). |
| B-02 | **Log out** | Returns to Welcome. Music keeps playing. | Removed with Profile |
| B-03 | **Profile**: name, picture, followers, following | Hard-coded "Sam Rivera", 14 followers, 62 following | Profile becomes Settings. The Profile design stays in the canvas. |
| B-04 | **Edit profile** and **Share profile** | Buttons do nothing | Removed with Profile |

### Online catalog and discovery
These need an online music source.

| Id | Feature | Today | After plan_2 |
|---|---|---|---|
| B-05 | **Online catalog** of artists, albums and playlists | Invented sample data | Replaced by the files on the phone. No online source. |
| B-06 | **Browse by genre or mood** (Search → "Browse all": New releases, Indie, Hip-hop, Chill, Workout, Focus, Jazz, Made for you) | Every tile opens an unrelated sample album or playlist | "Browse all" shows six working tiles: Songs, Albums, Artists, Folders, Playlists, Videos. Browsing by genre is still missing; it could use the files' genre tags without going online. |
| B-07 | **"Made for you"** recommendations | A fixed list | Replaced by "Recently added". No recommendations. |
| B-08 | **Podcasts** (Home chip and Search tile) | "No podcasts yet" message; the tile opens an album | Both removed |
| B-09 | **Notifications / What's new** (Home bell and the Profile row) | Both do nothing | Both removed |
| B-10 | **Downloads and offline mode**: the Download button on playlists and albums, the Downloaded filter and marks in Library, the Offline mode switch, the Storage row | The button does nothing, the marks are fixed, the switch changes nothing, "1.2 GB" is made up | All removed. Local files are already offline, so this only matters with B-05. |
| B-11 | **Audio quality** setting | The row does nothing | Removed. It only matters for streaming. |

### Playback

| Id | Feature | Today | After plan_2 |
|---|---|---|---|
| B-12 | **Connect to a device / cast**: mini player, Now Playing, Video, and the Devices row in Profile | All four do nothing | All removed. Bluetooth and wired output work through Android itself. Casting needs a cast library and network access. |
| B-13 | **Normalize volume** | The switch changes nothing | Removed. Could be built from ReplayGain tags or Android's `LoudnessEnhancer`. |
| B-14 | **Real lyrics** | Every song shows the same sample lyrics | The lyrics card is hidden and the Lyrics screen says there are none. Needs lyrics read from the file's tags or from `.lrc` files. |
| B-15 | **Share lyrics** | The button does nothing | Hidden until B-14 |
| B-16 | **Like a video** | The Like pill does nothing | The pill is removed. A video can still be added to a playlist. |
| B-17 | **Subtitles from a separate `.srt` file** | None | Only subtitles inside the video file work |
| B-18 | **Crossfade** between songs | None | None |
| B-19 | **Android Auto** and Android's "resume playback" card | None | None. Needs a `MediaLibraryService`. |
| B-20 | **Home-screen widget** | None | None |
| B-21 | **Edit a song's tags** (title, artist, cover) | None | None |

### Look and feel

| Id | Feature | Today | After plan_2 |
|---|---|---|---|
| B-22 | **Colors taken from the cover art** | Fixed palette colors | Fixed palette colors, now chosen from the item's id |
| B-23 | **Mini player grows into Now Playing** (shared-element transition) | Slides up | Slides up |
| B-24 | **Tablet, foldable and landscape layouts** | Phone layout stretched | Only the video player handles landscape |
| B-25 | **Reopen on the screen you left** after Android closes the app | Starts again from the beginning | The queue and song come back (Task 11), but not the screen |
| B-26 | **Accessibility pass**: TalkBack, large text, 48 dp targets | Labels are in place, but no full check has been done | Same |

### Project and release

| Id | Item | Today |
|---|---|---|
| B-27 | **Automatic checks on GitHub** (build, lint, tests) | None |
| B-28 | **Screen and screenshot tests** | None. plan_2 adds unit tests only. |
| B-29 | **Signed release build** and baseline profile | The release APK is unsigned |
| B-30 | **License for the repository** | None, so others can't legally reuse the code |
| B-53 | **Test on Android 17** | Put off. On an API 37 emulator, run `adb shell cmd audio set-enable-hardening throw`, play in the background and resume from the notification. Expected: no `AudioHardening` exception in logcat. The app targets Android 17, where background audio that breaks the rules goes silent without an error. |
| B-54 | **Test on Android 8 to 12** | Put off. These versions use a different storage permission, file paths and cover-art loading, and Android 8 to 11 enter picture-in-picture another way. Test at least Android 8 (API 26), the oldest supported version. |
| B-55 | **Test on Android 13 to 15** | Put off. Lower risk: Android 14 and 15 use the same media permissions as the Android 16 emulator. Android 13 has no "allow only some videos" choice. |

## Covered by plan_2

| Id | Where | Missing or fake today | Task |
|---|---|---|---|
| B-31 | Whole app | No songs or videos from the phone. Every track plays the same 7-second file. | 3–6 |
| B-32 | Whole app | Generated covers only, no real artwork | 7 |
| B-33 | Whole app | Playback stops when the app closes. No notification or lock-screen controls. | 8 |
| B-34 | Whole app | Likes are lost when the app closes | 9 |
| B-35 | Home | Shelves are fixed. **Music** shows the same as **All**. | 6, 9 |
| B-36 | Search | "Start browsing" and "Browse all" tiles open unrelated albums | 6 |
| B-37 | Library | **+** (create playlist) does nothing | 10 |
| B-38 | Library | "Recents" sort is a fixed order, and pins are fixed | 6, 9 |
| B-39 | Playlist / album | The save heart isn't remembered and changes nothing else | 9 |
| B-40 | Playlist / album | **More options** does nothing | 10 |
| B-41 | Artist | **Follow** isn't remembered and changes nothing else. Listener and play counts are invented. | 4, 9 |
| B-42 | Artist | **More options** does nothing | 10 |
| B-43 | Song rows | `…` does nothing on Search results and Artist, and opens the artist on playlists and albums | 10 |
| B-44 | Queue | The drag handle is only drawn. Songs can't be reordered, removed or added. | 11 |
| B-45 | Now Playing | **More options** does nothing (becomes sleep timer, speed, equalizer and song options) | 12 |
| B-46 | Now Playing | **Share** does nothing (moves into song options) | 18 |
| B-47 | Video | Always plays the same demo clip, with invented titles and view counts | 13, 14 |
| B-48 | Video | Tapping an "Up next" video does nothing | 14 |
| B-49 | Video | **Share** and **Save** do nothing (Save becomes "Add to playlist") | 14, 18 |
| B-50 | Video | Stops when you leave the screen. No background play or picture-in-picture. | 15, 16 |
| B-51 | Profile | The settings rows change nothing. A real Settings screen replaces them. | 17 |
| B-52 | Project | No unit tests | 1 onward |
| B-56 | Project | Nobody knows where the demo files `audio.mp3` and `birds.mp4` came from. Files we generate ourselves replace them. | 1 |
