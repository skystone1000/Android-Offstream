---
title: Offstream backlog
last_updated: 2026-12-24
scope: Every feature, screen and control that is missing from the app today. Checked against the code on 2026-12-23.
---

# Offstream backlog

[plan_7_backup-and-move](plans/plan_7_backup-and-move.md) has finished B-28, B-57, B-62 and B-63. The other rows have no plan yet. What [plan_2_local-media-player](plans/plan_2_local-media-player.md) (B-31 to B-52 and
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

### Project and release

| Id | Item | Today |
|---|---|---|
| B-27 | **Automatic checks on GitHub** (build, lint, tests) | None |
| B-29 | **Signed release build** and baseline profile | The key exists, and the bundle of 2.0.0 is signed with it, made in Android Studio. `keystore.properties` isn't filled in yet, so Gradle on the command line still makes unsigned builds: [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md#2-signing-key-set-up-once). There is no baseline profile of our own. It needs new libraries, and a real phone to measure whether it helps. |
| B-65 | **Google Play**: from the closed test to production | Version 2.0.0, the listing and the declarations were sent to Google on 2026-12-24 and are in review, for a closed test in India. After the approval, at least 12 testers have to join and stay for 14 days in a row before the app can go to production. What else is open: [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md#what-is-still-open). The icon, feature graphic, screenshots, texts and the privacy policy are in [`Assets/play-store/`](../Assets/play-store/README.md). The policy's public address is [its page on GitHub](https://github.com/skystone1000/Android-Offstream/blob/main/Assets/play-store/05-listing-text/PRIVACY-POLICY.md). Not recorded: the video of the background playback ([shot list](../Assets/play-store/05-listing-text/PLAY-CONSOLE-TEXT.md#5-shot-list-for-the-required-video)), which Google hasn't asked for yet. |
| B-64 | **Check the name before publishing in a store** | Partly done. On 2026-12-24 the registers of the US and the EU had no live trademark "Offstream" for software, music or video. **Left: India's own register** ([how](RELEASE-CHECKLIST.md#before-anything-else)). A company in Los Angeles is called [Offstream](plans/plan_8_rename-to-offstream.md#the-name-has-a-known-conflict) too and still works in music. Its two US filings are [abandoned](https://tsdr.uspto.gov/statusview/sn90530547) and [cancelled](https://tsdr.uspto.gov/statusview/sn86973054), but it could still object to the name. |
| B-30 | **License for the repository** | None, so others can't legally reuse the code |
| B-61 | **Check Android Auto for real**, in a car or with Google's desktop simulator | Only an automated test reads the lists. The look, voice search and covers in a car are unchecked. So are long lists in a car that asks for all of one at once: Media3 cuts them at 262 KB. Cars with their own Android system get no covers, because `ArtworkProvider` doesn't know them. |
| B-53 | **Test on Android 17** | Put off. On an API 37 emulator, run `adb shell cmd audio set-enable-hardening throw`, play in the background and resume from the notification. Expected: no `AudioHardening` exception in logcat. The app targets Android 17, where background audio that breaks the rules goes silent without an error. |
| B-54 | **Test on Android 8 to 12** | Put off. These versions use a different storage permission, file paths and cover-art loading, and Android 8 to 11 enter picture-in-picture another way and choose the widget's layout another way. On Android 8 a car that starts a song can't be recognised, so nothing plays there. Test at least Android 8 (API 26), the oldest supported version. Also check that genres show up on all of them, and that lyrics and subtitle files are found: Android 10 may hide them from apps. |
| B-55 | **Test on Android 13 to 15** | Put off. Lower risk: Android 14 and 15 use the same media permissions as the Android 16 emulator. Android 13 has no "allow only some videos" choice. |
