---
title: Musify backlog
last_updated: 2026-12-23
scope: Every feature, screen and control that is missing from the app today. Checked against the code on 2026-12-23.
---

# Musify backlog

[plan_7_backup-and-move](plans/plan_7_backup-and-move.md) covers B-57, B-62 and B-63, and has finished B-28. The other rows have no plan yet. What [plan_2_local-media-player](plans/plan_2_local-media-player.md) (B-31 to B-52 and
B-56), [plan_3_richer-local-library](plans/plan_3_richer-local-library.md) (B-06, B-13 to B-17, B-22, B-25 and B-58),
[plan_4_beyond-the-app](plans/plan_4_beyond-the-app.md) (B-19, B-20, B-59 and B-60),
[plan_5_adaptive-and-accessible](plans/plan_5_adaptive-and-accessible.md) (B-23, B-24, B-26 and the screen tests of B-28) and
[plan_6_crossfade-and-tag-editing](plans/plan_6_crossfade-and-tag-editing.md) (B-18 and B-21) finished is gone from this list and described in [FEATURES.md](FEATURES.md).

**Keeping it current:** when a row is built, delete it here and describe the feature in [FEATURES.md](FEATURES.md).
When you draw a control that does nothing yet, add a row. Ids are never reused.

## Left to build

### Accounts and profile
These all need an account system (a backend or Firebase Auth) and the `INTERNET` permission, which the app deliberately doesn't have.

| Id | Feature | Today |
|---|---|---|
| B-01 | **Sign up, continue with phone number, log in** | The Welcome screen is replaced by the media-access screen. The Welcome design stays in the canvas (`Main.dc.html`), and the code stays in git (`5f2192a`). |
| B-02 | **Log out** | Removed with Profile |
| B-03 | **Profile**: name, picture, followers, following | Profile becomes Settings. The Profile design stays in the canvas. |
| B-04 | **Edit profile** and **Share profile** | Removed with Profile |

### Online catalog and discovery
These need an online music source.

| Id | Feature | Today |
|---|---|---|
| B-05 | **Online catalog** of artists, albums and playlists | Replaced by the files on the phone. No online source. |
| B-07 | **"Made for you"** recommendations | Replaced by "Recently added". No recommendations. |
| B-08 | **Podcasts** (Home chip and Search tile) | Both removed |
| B-09 | **Notifications / What's new** (Home bell and the Profile row) | Both removed |
| B-10 | **Downloads and offline mode**: the Download button on playlists and albums, the Downloaded filter and marks in Library, the Offline mode switch, the Storage row | All removed. Local files are already offline, so this only matters with B-05. |
| B-11 | **Audio quality** setting | Removed. It only matters for streaming. |

### Playback

| Id | Feature | Today |
|---|---|---|
| B-12 | **Connect to a device / cast**: mini player, Now Playing, Video, and the Devices row in Profile | All removed. Bluetooth and wired output work through Android itself. Casting needs a cast library and network access. |

### Your data

| Id | Feature | Today |
|---|---|---|
| B-62 | **Back up, restore and move to a new phone** | None. Playlists, likes and play counts are lost with the app or the phone. Android's own backup is off, because the stored ids mean other files on another phone (B-57). |
| B-63 | **Import and export playlist files** (`.m3u`, `.m3u8`) | None. Playlists from other players can't be used, and Musify's can't leave it. |

### Project and release

| Id | Item | Today |
|---|---|---|
| B-27 | **Automatic checks on GitHub** (build, lint, tests) | None |
| B-29 | **Signed release build** and baseline profile | The release APK is unsigned |
| B-30 | **License for the repository** | None, so others can't legally reuse the code |
| B-61 | **Check Android Auto for real**, in a car or with Google's desktop simulator | Only an automated test reads the lists. The look, voice search and covers in a car are unchecked. So are long lists in a car that asks for all of one at once: Media3 cuts them at 262 KB. Cars with their own Android system get no covers, because `ArtworkProvider` doesn't know them. |
| B-53 | **Test on Android 17** | Put off. On an API 37 emulator, run `adb shell cmd audio set-enable-hardening throw`, play in the background and resume from the notification. Expected: no `AudioHardening` exception in logcat. The app targets Android 17, where background audio that breaks the rules goes silent without an error. |
| B-54 | **Test on Android 8 to 12** | Put off. These versions use a different storage permission, file paths and cover-art loading, and Android 8 to 11 enter picture-in-picture another way and choose the widget's layout another way. On Android 8 a car that starts a song can't be recognised, so nothing plays there. Test at least Android 8 (API 26), the oldest supported version. Also check that genres show up on all of them, and that lyrics and subtitle files are found: Android 10 may hide them from apps. |
| B-55 | **Test on Android 13 to 15** | Put off. Lower risk: Android 14 and 15 use the same media permissions as the Android 16 emulator. Android 13 has no "allow only some videos" choice. |
| B-57 | **Keep playlists when MediaStore gives files new ids** (after its data was cleared, or on a new phone) | Playlists and likes only store ids, so they lose those files. They could also store the path and match by it. On Android 16 it couldn't be reproduced: moving, renaming, copying back and wiping MediaStore's data all kept the ids, and so did a memory card that Android had been told to forget. Check older versions first (B-54). |
