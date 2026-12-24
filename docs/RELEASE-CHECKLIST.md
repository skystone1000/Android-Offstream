---
title: Offstream release checklist
last_updated: 2026-12-24
scope: How to ship a release of Offstream, from the build settings and the signing key to a tested APK (GitHub, sideloading) or app bundle (Google Play). Used again for every release.
---

# Offstream release checklist

Work from top to bottom. §1 and §2 are set up once. §3 to §5 and §7 are for every release. §6 is only for Google Play.

Every Gradle command runs from `Offstream/`, not from the repository root. You need JDK 17 or newer; the one in Android Studio works:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

**Current state:** `versionCode 2`, `versionName "2.0.0"`. On 2026-12-24 this version went to Google Play for a closed test, and it is in Google's review. Nothing is public yet, and there is no git tag and no GitHub release. [What is still open](#what-is-still-open) lists what is left.

---

## 1. Release build settings: done

These are in [`app/build.gradle.kts`](../Offstream/app/build.gradle.kts), [`app/proguard-rules.pro`](../Offstream/app/proguard-rules.pro) and the
[manifest](../Offstream/app/src/main/AndroidManifest.xml). Only check that they are still there.

| Setting | Value | Why |
|---|---|---|
| `isMinifyEnabled` | `true` | R8 removes unused code and shortens names |
| `isShrinkResources` | `true` | Removes unused resources |
| `debuggable` | `false` (the default) | Nobody can attach a debugger to a release |
| `proguardFiles` | `proguard-android-optimize.txt` and `proguard-rules.pro` | Android's defaults and our own rules |
| Debug messages | Removed by a rule | They name songs and files. Warnings and errors stay. |
| `ACCESS_NETWORK_STATE` | Removed in the manifest | Media3 adds it for streaming. Offstream only plays files. |
| Baseline profile | The ones Compose and other libraries bring (`compileReleaseArtProfile`) | Faster start. Offstream has none of its own ([B-29](BACKLOG.md#project-and-release)). |

**Rules that are left out on purpose:**

- **`-keepattributes SourceFile,LineNumberTable` and `-renamesourcefileattribute SourceFile`.** Older guides ask for them. This version of R8 keeps line numbers by itself, and writes the id of the
  matching `mapping.txt` into every line of a crash report (`r8-map-id-…`). With the two rules that id was gone, so nobody could tell which mapping a report belongs to.
- **Enum rules.** `proguard-android-optimize.txt` has them.
- **Rules for stored data.** `kotlinx-serialization` brings its own, and names in the files come from the source code, not from the shortened classes.

A library that finds classes or resources by name (`Class.forName`, `getIdentifier`, Gson) needs a `-keep` rule of its own. After adding any library, repeat the smoke test in §3.

---

## 2. Signing key: set up once

Android only installs signed APKs, and only updates an app when the new version has **the same key**. If you lose the key, nobody can update an Offstream they got outside Google Play. They would have to uninstall it, and with it their playlists and likes.

- [x] **The build uses `Offstream/keystore.properties`** when it is there. Without it the build works too, but the APK is called `app-release-unsigned.apk` and can't be installed. If a value is missing, the build stops and says which.
- [x] **Git ignores `keystore.properties`, `*.jks` and `*.keystore`.**
- [x] **Make the key,** once, in a folder outside the repository. `keytool` asks for a password and a name:

  ```bash
  mkdir -p ~/keys && keytool -genkeypair -v -keystore ~/keys/offstream-release.jks -alias offstream -keyalg RSA -keysize 4096 -validity 10000
  ```

  The key exists: the bundle of 2.0.0 is signed with it. Don't make a second one.

- [ ] **Fill in the file.** Not done yet, so only Android Studio can make a signed build ([§4](#4-build)). Copy the template, then write the path and the password into the copy. `storeFile` needs the full path (`/Users/you/keys/offstream-release.jks`), because `~` doesn't work. `keyPassword` is the same as `storePassword`.

  ```bash
  cp keystore.properties.template keystore.properties
  ```

- [ ] **Keep a copy** of the `.jks` file and its password somewhere else, such as a password manager.
- [x] **For Google Play:** Play App Signing is on since the first upload. Google signs with **a key it made itself**, which is its default. Your key only proves that an upload comes from you.
- [ ] **Before you publish an APK elsewhere,** decide about the keys. An APK signed with your key and the version from Google Play have different keys, so neither can update the other. There are [two ways out](https://support.google.com/googleplay/android-developer/answer/9842756): download the signed universal APK from the Play Console and publish that one, or give Google your key. The second one only works until a release goes to open testing or production.

---

## 3. Before the build, every release

- [ ] **Version.** In `app/build.gradle.kts`, raise `versionCode` by at least 1 above anything published, and set `versionName`. Settings shows the name. `2` is used up, because it is in the Play Console: the next upload needs at least `3`.
- [ ] **Code.** On `main`, `git status` is clean, and this finds nothing:

  ```bash
  grep -rnE 'println|printStackTrace|TODO|FIXME' app/src/main/java
  ```

- [ ] **Unit tests and lint.** All tests pass, and lint has 0 errors:

  ```bash
  ./gradlew :app:testDebugUnitTest :app:lintDebug
  ```

- [ ] **Tests on the emulator** "Medium Phone" with Android 16. **They remove the installed Offstream and its data.** They need the files of `tools/make-test-media.sh --push`:

  ```bash
  ./gradlew :app:connectedDebugAndroidTest
  ```

- [ ] **Stored data can still be read.** Offstream has no database. Playlists, likes and play counts are JSON (`UserData`), and **a file that can't be parsed is replaced with an empty one**, so a careless change deletes them without a message. When something in `userdata/`, `settings/` or `playback/SessionRepository.kt` changed:
  - New fields have a default value. No field or enum value was renamed or removed, and no field got another type.
  - If an older version can't make sense of a new backup, `FORMAT` in `userdata/Backup.kt` went up.
  - An update from the last published version, not only a new install, keeps the playlists, likes and settings.
- [x] **What moves to another phone** is decided: nothing goes to Google's cloud backup, and Android 12 and newer copy the user's data when a new phone is set up from the old one ([ARCHITECTURE.md](ARCHITECTURE.md#user-data-userdata-and-settings-settings)). Look at it again only when something new is stored.
- [ ] **Smoke test of the release build** (next section). R8 can break what works in a debug build.

### Smoke test

Install the signed release build on a phone or emulator:

```bash
./gradlew :app:installRelease
```

This needs `keystore.properties`. Without it, make a signed APK in Android Studio ([§4](#4-build)) and install that one with `adb install`.

A debug build has another key, so Android refuses to install a release over it. **Uninstalling the debug build deletes its playlists and likes.** Save them first with Settings, **Back up**, and restore them afterwards.

- [ ] First start: "Allow access", Android's two questions, then Home with your songs. After a restart it doesn't ask again.
- [ ] Play a song, skip, shuffle, open the queue. Close the app: the music goes on, with a notification.
- [ ] Like a song, make a playlist, change every setting. Force-stop the app and open it: all of it is still there, with the last queue paused.
- [ ] Lyrics, crossfade, and "Level the volume".
- [ ] A video: subtitles, full screen, and leaving it with each of the three settings (small window, sound only, pause).
- [ ] Back up to a file and restore it.
- [ ] Edit a song's title and cover while it plays.
- [ ] The widget, and "Open with Offstream" from a file manager.
- [ ] Turn the phone, and use the back gesture on every kind of page.
- [ ] No crash of Offstream in here:

  ```bash
  adb logcat -d -b crash
  ```

---

## 4. Build

**An APK,** for a GitHub release or to install directly:

```bash
./gradlew clean :app:assembleRelease
```

It is written to `app/build/outputs/apk/release/app-release.apk`.

**An app bundle,** the only thing Google Play accepts:

```bash
./gradlew clean :app:bundleRelease
```

It is written to `app/build/outputs/bundle/release/app-release.aab`.

**Without `keystore.properties`,** use **Build → Generate Signed App Bundle or APK** in Android Studio, which asks for the key. It writes to `app/release/`, which git ignores. The bundle of 2.0.0 was made this way.

Both also write `app/build/outputs/mapping/release/mapping.txt`. **Keep the one of every published build**, because `clean` deletes it and crash reports can't be read without it. It has about 60 MB, zipped 5 MB. To read a crash report:

```bash
~/Library/Android/sdk/cmdline-tools/latest/bin/retrace app/build/outputs/mapping/release/mapping.txt crash.txt
```

---

## 5. After the build

`BT` is the folder of the newest build tools:

```bash
BT=$(ls -d ~/Library/Android/sdk/build-tools/* | tail -1); APK=app/build/outputs/apk/release/app-release.apk
```

- [ ] **Signed with the release key.** The name is what you typed for the key, **not** `CN=Android Debug`:

  ```bash
  $BT/apksigner verify --print-certs $APK
  ```

  For a bundle: `jarsigner -verify app/build/outputs/bundle/release/app-release.aab` says "jar verified".
- [ ] **Permissions.** Libraries can add some, so look at the built APK and not at our manifest:

  ```bash
  $BT/aapt2 dump permissions $APK
  ```

  Only these eight: `READ_EXTERNAL_STORAGE` (up to Android 12), `READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `WAKE_LOCK`,
  and `com.skystone1000.offstream.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which AndroidX uses inside the app. **Nothing with `INTERNET` or `NETWORK`:** the README and the app promise that nothing leaves the phone.
- [ ] **Native libraries fit phones with 16 KB memory pages.** It ends with "Verification successful":

  ```bash
  $BT/zipalign -c -P 16 4 $APK && echo "Verification successful"
  ```

- [ ] **Size.** The APK of 2.0.0 has 5.2 MB, of which 1.9 MB are the demo song and video. A jump means that a library came along.

---

## 6. Google Play

Rules checked on 2026-12-24. Google changes them often, so follow the Console where it says something else.

### Before anything else
- [ ] **The name.** A company in the music business is called Offstream too ([B-64](BACKLOG.md#project-and-release), [plan 8](plans/plan_8_rename-to-offstream.md#the-name-has-a-known-conflict)). Checked on 2026-12-24: the registers of the US and the EU have no live trademark "Offstream" for software, music or video. **India is still open.** [TMview](https://www.tmdn.org/tmview/) shows none, but its Indian data is from May 2026 and may have gaps. Search [India's own register](https://tmrsearch.ipindia.gov.in/tmrpublicsearch/) in classes 9, 41 and 42; it asks for a one-time code. The package name can't change any more since the first upload. The name people see still can.
- [ ] **Your account.** A personal developer account made after November 13, 2023 first needs a [closed test](https://support.google.com/googleplay/android-developer/answer/14151465) with at least 12 testers for 14 days in a row. The test is set up for India, with a list of email addresses. Once Google has approved it, copy the link from the **Testers** tab and send it to the testers. Being on the list isn't enough: at least 12 have to join and stay.
- [ ] **Trader status.** Declare it in the Console by February 2027. Without it, Google removes all apps of the account from Google Play.

### Declarations (Monitor and improve → App content)
The answer to every question is written out in [PLAY-CONSOLE-TEXT.md](../Assets/play-store/05-listing-text/PLAY-CONSOLE-TEXT.md). Tick a line here once it is in the Console.

- [ ] **[Foreground service](https://support.google.com/googleplay/android-developer/answer/13392821):** type "media playback", with the uses "Media playback" and "Show Picture in Picture". The Console didn't ask for it before the first review, but it still can. Then **a link to a video is required,** and it isn't recorded yet. It has to show a user starting the playback and the small window: [shot list](../Assets/play-store/05-listing-text/PLAY-CONSOLE-TEXT.md#5-shot-list-for-the-required-video).
- [x] **[Photo and video permissions](https://support.google.com/googleplay/android-developer/answer/14115180):** `READ_MEDIA_VIDEO` is only for apps whose main purpose needs access to all videos. Offstream lists and plays every video on the phone, which a photo picker can't do. Google names galleries as an example, but not video players, so **it could be refused**. The form isn't in the list under App content: an error in the preview of the release leads to it.
- [x] **Data safety:** nothing is collected or shared.
- [x] **Privacy policy:** [written](../Assets/play-store/05-listing-text/PRIVACY-POLICY.md) and checked against the code. It has the publisher and the contact address. Its public address is [its page on GitHub](https://github.com/skystone1000/Android-Offstream/blob/main/Assets/play-store/05-listing-text/PRIVACY-POLICY.md), so don't move or rename the file. Google [requires a link or the text inside the app too](https://support.google.com/googleplay/android-developer/answer/10144311): Settings, "About", **Privacy policy** opens the same page. When the app starts to read, store or pass on something new, change the policy.
- [x] **Content rating, target audience, ads (none), app access (no login)**, and "no" for advertising ID, government, financial and health. The rating is Everyone, PEGI 3 or 3+, depending on the region.

### Android Auto
- [ ] The manifest declares Android Auto, so Google also [reviews Offstream as a car app](https://developer.android.com/training/cars/distribute). There is no such review for internal testing. In a closed test you are only told about problems, but **in an open test or in production they get the release rejected**. The bundle in the closed test declares it. Check it in a car or with Google's desktop simulator before you go further ([B-61](BACKLOG.md#project-and-release)), or leave Android Auto out by removing the `com.google.android.gms.car.application` entry from the manifest.

### Store listing

The files are in [`Assets/play-store/`](../Assets/play-store/README.md), in the order to upload them, with their measured sizes and lengths.

- [x] Upload the pictures and paste the texts. Done on 2026-12-24, with the name "Offstream". All 18 pictures are labelled as made with AI, which the Console asks about.
- [ ] When a screen in the pictures has changed since, make new ones.

| What | Google wants |
|---|---|
| App name, short and full description | At most 30, 80 and 4000 characters |
| App icon | 512 × 512, 32-bit PNG, at most 1 MB |
| Feature graphic | 1024 × 500, JPEG or PNG without transparency |
| Phone screenshots | 2 to 8, 16:9 or 9:16, 320 to 3840 pixels a side, at most 8 MB. Added text takes at most 20% of the picture. **The pictures in `docs/screenshots/` are too tall** (540 × 1200). |
| Tablet screenshots | 4 to 8 each for 7 and 10 inches, 16:9 or 9:16, 1080 to 7680 pixels a side, without added text |
| Category, contact email | Music & Audio; the same address as in the policy |

Everything shown has to be original: no real artists, covers or lyrics.

### Upload
- [ ] Upload `app-release.aab` to **internal testing**, install it from there, and only then promote it. `mapping.txt` is in the bundle already. 2.0.0 skipped this and went straight to the closed test.
- [ ] A warning about missing **debug symbols for native code** is expected and doesn't block anything. Offstream has no native code of its own, only two small libraries from AndroidX (`graphics-path` and `datastore`).
- [x] **Send it for review:** Publishing overview → **Submit changes for review**. Google says a review usually takes up to 7 days. 2.0.0 was sent on 2026-12-24. Managed publishing is off, so the test starts by itself once it is approved. If you find a problem before that, **Remove changes** on the same page takes everything back.

---

## 7. Publish

- [ ] **Release branch:** every version sent to Google Play gets a branch `release/<version>`, at the commit its bundle was built from. New work goes to `main`, so two release branches show what changed between two versions (`git diff release/2.0.0 release/<next>`). 2.0.0 has `release/2.0.0`, at `f33d022`:

  ```bash
  git branch release/<version> <commit> && git push -u origin release/<version>
  ```

- [ ] **Tag the commit** you built from. If newer commits came after it, put its id behind the tag name (`git tag v2.0.0 f33d022`):

  ```bash
  git tag v2.0.0 && git push origin v2.0.0
  ```

- [ ] **GitHub release:** attach the APK as `Offstream-2.0.0.apk` (which one: [§2](#2-signing-key-set-up-once)), and the zipped `mapping.txt`. Say in the notes that it needs Android 8 or newer and was only tested on Android 16.
- [ ] **[Developer verification](https://developer.android.com/developer-verification/guides):** by Google's plan, since September 30, 2026, Android phones in Brazil, Indonesia, Singapore and Thailand only install apps of registered developers the normal way, also from outside Google Play. Others need extra steps. The rest of the world follows in 2027. To reach everyone with the APK, register `com.skystone1000.offstream` and its key in the Android Developer Console.
- [ ] **On Google Play:** start with a small share of the users, and watch crashes and "not responding" in Android vitals for the first days. Offstream was never tried on Android 8 to 15 ([B-54, B-55](BACKLOG.md#project-and-release)).
- [ ] **Docs:** update the README and this file if something about the process changed.

---

## What is still open

| # | What | Where | Needed for |
|---|---|---|---|
| 1 | Smoke test of the build signed with your key, on a real phone | [§3](#smoke-test) | APK and Play. Best while the review is running. |
| 2 | Search India's trademark register for the name (B-64) | [§6](#before-anything-else) | Play. Best while the review is running. |
| 3 | Send the link to the testers. At least 12 have to stay for 14 days in a row. | [§6](#before-anything-else) | Production on Play |
| 4 | Android Auto: check it, or leave it out | [§6](#android-auto) | Open test and production on Play |
| 5 | Record the video of the background playback, and paste its link | [§6](#declarations-monitor-and-improve--app-content) | Play, once Google asks |
| 6 | Trader status, by February 2027 | [§6](#before-anything-else) | Play |
| 7 | Fill in `keystore.properties`, and keep a copy of the key | [§2](#2-signing-key-set-up-once) | Signed builds from the command line, and every update |
| 8 | Decide which key the APK gets | [§2](#2-signing-key-set-up-once) | APK |
| 9 | Developer verification | [§7](#7-publish) | APK, in some countries |

**The bundle sent to Google** was checked on 2026-12-24: signed with the release key, `versionCode 2`, only the eight permissions of §5, not debuggable, and with the link to the privacy policy. Google's automatic checks passed.

**Checked on 2026-12-24,** before the first release, with the settings of §1 and a test key:

- All 470 unit tests and all 94 tests on the Android 16 emulator pass. Lint has 0 errors.
- The minified build went through this without a crash: first start, playing, liking, settings, last queue, lyrics on Now Playing, a video as sound only and in the small window, backup and restore, editing a title, and coming back to the same page after Android ended the app.
- The checks of §5 pass, also "signed", with the test key. A shortened crash report could be turned back into names with `retrace`.
- **Not checked:** a real phone, anything but Android 16, and from the smoke test the widget, "Open with", crossfade by ear, subtitles, and the back gesture. The tests on the emulator cover crossfade and the layouts.
