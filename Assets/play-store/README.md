# Offstream: files for the Google Play listing

Everything to upload or paste for version 2.0.0 of `com.skystone1000.offstream`. The folders are numbered in the order of the Play Console. Everything was uploaded on 2026-12-24 and is in Google's review, together with a closed test. The few texts that aren't in the Console are named at the top of [PLAY-CONSOLE-TEXT.md](05-listing-text/PLAY-CONSOLE-TEXT.md). When you change a file here, change it in the Console too.

| Folder | Where it goes | What to do |
|---|---|---|
| `01-app-icon/` | Main store listing → App icon | Upload `play-icon-512.png` |
| `02-feature-graphic/` | Main store listing → Feature graphic | Upload `feature-graphic-1024x500.jpg` |
| `03-phone-screenshots/` | Main store listing → Phone screenshots | Upload all 8, in the order of their names |
| `03-tablet-screenshots/` | Main store listing → 7-inch and 10-inch tablet screenshots | Upload the same 8 to both |
| `05-listing-text/` | All text fields, store settings and App content | Work through [PLAY-CONSOLE-TEXT.md](05-listing-text/PLAY-CONSOLE-TEXT.md). Paste the address of [PRIVACY-POLICY.md](05-listing-text/PRIVACY-POLICY.md) on GitHub |

There is no `04`: that number is for a promotional video, which is optional and not made. The video that Google **requires** for background playback is another one. Its shot list is in [PLAY-CONSOLE-TEXT.md §5](05-listing-text/PLAY-CONSOLE-TEXT.md#5-shot-list-for-the-required-video).

## Before you submit

- [x] Put the publisher's name and the contact address into `PRIVACY-POLICY.md`.
- [x] Publish the policy. Its public address is [its page on GitHub](https://github.com/skystone1000/Android-Offstream/blob/main/Assets/play-store/05-listing-text/PRIVACY-POLICY.md), so don't move or rename the file.
- [x] Link it inside the app too: Settings, "About", **Privacy policy**.
- [ ] Record the video of background playback. Google hasn't asked for it yet.
- [ ] Search the trademark registers for the name (B-64). The US and the EU are done, India's own register is left. If the name changes, the feature graphic, phone picture 8, the texts and the policy change too.

The whole release is in [RELEASE-CHECKLIST.md](../../docs/RELEASE-CHECKLIST.md).

## Measured

Read from the finished files on 2026-12-24. Google's limits are from [its help page](https://support.google.com/googleplay/android-developer/answer/9866151) on the same day.

| File | Google wants | Measured | Transparency |
|---|---|---|---|
| `play-icon-512.png` | 512 × 512, 32-bit PNG, at most 1,024 KB | 512 × 512, 32-bit, 19 KB | Has the channel, fully opaque |
| `feature-graphic-1024x500.jpg` | 1024 × 500, no transparency | 1024 × 500, 119 KB | None |
| 8 phone screenshots | 2 to 8, 9:16, 320 to 3,840 px a side, at most 8 MB. From 1080 × 1920, Google may also recommend the app. | each 1080 × 1920 (9:16), 212 to 322 KB | None |
| 8 tablet screenshots | 4 to 8, 16:9 or 9:16, 1,080 to 7,680 px a side | 5 with 2560 × 1440 (16:9) and 3 with 1440 × 2560 (9:16), 161 to 518 KB | None |

| Text | Limit | Measured |
|---|---|---|
| App name | 30 | 9 |
| Short description | 80 | 73 |
| Full description | 4,000 | 2,325 |
| Alt texts, 17 of them | 140 each | 91 to 135 |
| Release notes | 500 | 355 |

The text above a phone screenshot takes 16% of the picture. Google wants at most 20%. The tablet screenshots have no added text, as Google asks.

## How the pictures were made

- **The icon** is drawn from `res/drawable/ic_launcher_foreground.xml` and `ic_launcher_background.xml`, cut to the part a launcher shows. The corners are square because Google rounds them itself.
- **Screenshots** show the real app, version 2.0.0, on the Android 16 emulator, with its screen set to 1080 × 1920, 2560 × 1440 and 1440 × 2560. Only the clock and the status icons were set to clean values. In the phone pictures, the bottom edge with Android's gesture bar is cut off.
- **Songs, artists, covers, lyrics and videos are invented** and were made for these pictures. A web search on the same day found no musician called Ivo Lantern, Mira Solene, Oskar Vale, Tessel Row or Kite & Copper.
- **Colors** are the app's (`ui/theme/Color.kt`), some a little lighter or darker so that the text is easy to read: its contrast is 5.9:1 or more. Like the pages of the app, each phone picture has one color as its background.
- **Fonts** are the app's: Space Grotesk and Inter, both under the SIL Open Font License.
