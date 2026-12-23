---
title: Rename to Offstream - app, package, code, docs, designs and repository
status: completed
last_updated: 2026-12-23
scope: Renames Musify to Offstream everywhere, moves the package to com.skystone1000.offstream, keeps Musify backups restorable, and renames the GitHub repository to Android-Offstream. No new feature and no change to the look.
---

# Rename to Offstream Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (recommended) or superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Nothing the user, a contributor or a store sees says Musify, `com.example` or Spotify Clone any more, and nobody loses a playlist or a like over it.

**Architecture:** One script renames folders, files, the package and every mention in a single commit, so no half-renamed state is ever committed. The one place where the old name is data, the `app` field of a backup file, gets a rule and a test of its own.

**Tech Stack:** what the app has now. **No new library and no new permission.**

**Spec:** the [Spec](#spec) section below.

## Spec

### The new names

| What | Now | New |
|---|---|---|
| App name | Musify | Offstream |
| `applicationId` and `namespace` | `com.example.musify` | `com.skystone1000.offstream` |
| Gradle folder and project | `Musify/` | `Offstream/` |
| Names in the code | `MusifyApp`, `MusifyColors`, `MusifyTheme`, `Theme.Musify`, … | `OffstreamApp`, `OffstreamColors`, `OffstreamTheme`, `Theme.Offstream`, … |
| Session commands | `musify.SLEEP`, … | `offstream.SLEEP`, … |
| GitHub repository | `skystone1000/Android-Spotify-Clone` | `skystone1000/Android-Offstream` |
| Repository description | Spotify clone with audio and video functionality | Offline music and video player for Android, in Kotlin and Jetpack Compose |

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | **Is the name final?** | **Needs the user's OK before Task 1,** see [below](#the-name-has-a-known-conflict). |
| D2 | A new GitHub repository, or rename this one | **Rename.** The history stays and the old address redirects. |
| D3 | Backups made by Musify | **Can be restored, for good.** They are the only way to bring the likes, play counts and settings of an installed Musify to Offstream. New backups say `offstream`. |
| D4 | Plans 1 to 7 | **Stay as they are.** They record what was done, under the name of that time. `CLAUDE.md` says so. |
| D5 | `Screenshots/` of the 2021 app | **Delete.** One shows a real band's song, and what looks like its logo, against our own rule. |
| D6 | The Git history | **Not rewritten.** That logo stays in commits from 2021. Removing it would change every commit id. |
| D7 | Logo, colors, version number | **Unchanged.** |

### The name has a known conflict

[Offstream](https://offstream.com/) is a working entertainment studio in Los Angeles. It produces and licenses music, and has a division called Offstream Music Group. No app
and no trademark registration of theirs was found, but only the web was searched, not the registers. As a repository name this is a small risk. In a store, the same name in the
same field can lead to a complaint and to the app being taken down. After publishing, the package name can never change.

For another name, replace `Offstream` and `offstream` in this plan and in the script. Nothing else changes, except "an" before the name.

### What was tested before writing this

Checked on 2026-12-23 in a throwaway copy, with the script of Task 1:

- **The script finds everything.** It moves all 273 files. After it, only the two sentences about Spotify in `CONTRIBUTING.md` and `README.md` are left.
- **The renamed app builds.** All 469 unit tests pass (one of them new), lint has 0 errors, and the debug and release APKs are `com.skystone1000.offstream`, "Offstream". In the release APK, the only "musify" left is the one that Task 1 Step 8 adds.
- **Without the fix of Task 1, every Musify backup is refused** as "not a backup". The existing tests don't notice, because the script renames them too. The new test does.
- **The demo song can get new tags without new sound:** the same checksum before and after.
- **Five of the 40 test pictures and five of the 17 README screenshots show the name.** Found by reading the text in all of them. The demo video doesn't show it.
- **Not tested yet:** anything on the emulator. So whether the longer name fits, both apps on one phone, and a real backup going from one to the other are checked in Tasks 2 and 3.

## Global Constraints

- Every Gradle command runs from `Offstream/` (until Task 1 Step 3: `Musify/`). minSdk 26, target 37, JDK 17. No new dependency, no new permission.
- **No step may lose a like or a playlist.** An installed Musify is never uninstalled by this plan; the user does that.
- The old name may only be left in: plans 1 to 7 and this one, `OLD_APP` in `userdata/Backup.kt` with its test, and the sentences in the docs that say what the app used to be called.
- "an Offstream", not "a Offstream".
- Old Android versions: only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`.
- Designs: the existing canvas (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw) is changed in place. Never a new artifact.
- `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease` must succeed before each commit.
- Work on a branch `rename-to-offstream`. Merging, pushing and Task 5 need the user's OK.

## Review Focus

1. **A backup from the installed Musify, opened in Offstream.** Expected: playlists, likes, play counts and settings all arrive. A plain search and replace breaks this, and the renamed tests would still pass. Tests: Task 1 Step 6, Task 3 Step 3.
2. **Both apps on one phone.** Expected: both can be installed, and covers, widget and playback of one don't touch the other. Check: Task 3 Step 2.
3. **The name is three letters longer.** Expected: nothing is cut off, also with 200 % text. Tests: Task 2 Step 1.
4. **The release build.** Expected: it starts and plays, because the manifest and R8 still find every renamed class. Check: Task 3 Step 4.
5. **An old clone or link.** Expected: the old address still leads to the repository, for the web page and for `git fetch`. Check: Task 5 Step 4.

## File Structure

| File | Change | Task |
|---|---|---|
| Everything under `Musify/` | Moved to `Offstream/`, package and names replaced by the script | 1 |
| `userdata/Backup.kt`, `BackupTest.kt` | Reads backups of both names | 1 |
| `res/raw/demo_song.mp3` | Artist and album in its tags | 1 |
| `app/src/androidTest/assets/screens/` | 5 new pictures | 2 |
| `docs/screenshots/` | 5 new screenshots | 2 |
| `README.md`, `CONTRIBUTING.md`, `CLAUDE.md`, `docs/*.md` | Names by the script, the rest by hand | 1, 2 |
| `Screenshots/` | Deleted | 2 |

Paths below start at `Offstream/app/src/main/java/com/skystone1000/offstream/`, unit tests at `Offstream/app/src/test/java/com/skystone1000/offstream/`.

---

### Task 1: Code, package and folders

**Interfaces — Produces:** the names in [the table](#the-new-names); `private const val APP = "offstream"` and `private const val OLD_APP = "musify"` in `Backup.kt`

- [x] **Step 1:** Ask the user to confirm the name (D1). Then `git switch -c rename-to-offstream`, on a clean tree. `git status --short` must print nothing.
- [x] **Step 2:** Keep the old app for Task 3: `cd Musify && ./gradlew :app:assembleDebug`, then copy `app/build/outputs/apk/debug/app-debug.apk` out of the repository as `musify.apk`.
- [x] **Step 3:** Save this script outside the repository and run it from the repository root with `python3 -I <path>/rename.py`.

```python
import re, subprocess
from pathlib import Path
git = lambda *a: subprocess.run(["git", *a], check=True, capture_output=True, text=True).stdout
git("mv", "Musify", "Offstream")
for part in ("main", "test", "androidTest"):
    java = Path(f"Offstream/app/src/{part}/java/com")
    (java / "skystone1000").mkdir(parents=True)
    git("mv", f"{java}/example/musify", f"{java}/skystone1000/offstream")
for path in git("ls-files", "*Musify*.kt").split():
    git("mv", path, str(Path(path).with_name(Path(path).name.replace("Musify", "Offstream"))))
def imports_sorted(lines):
    found = [l for l in lines if l.startswith("import ")]
    return found == sorted(found)
for path in map(Path, git("ls-files", "-z").strip("\0").split("\0")):
    if path.parts[:2] == ("docs", "plans"): continue  # Records of what was done then.
    data = path.read_bytes()
    if b"\0" in data: continue
    old = data.decode()
    new = old.replace("com.example.musify", "com.skystone1000.offstream").replace("com/example/musify", "com/skystone1000/offstream")
    new = new.replace("Android-Spotify-Clone", "Android-Offstream")
    new = re.sub(r"\b([Aa]) ([`\[*“]*)Musify", r"\1n \2Offstream", new)
    new = new.replace("Musify", "Offstream").replace("musify", "offstream")
    if new == old: continue
    if path.suffix == ".kt" and imports_sorted(old.split("\n")):
        lines = new.split("\n"); at = [i for i, l in enumerate(lines) if l.startswith("import ")]
        for i, l in zip(at, sorted(lines[i] for i in at)): lines[i] = l
        new = "\n".join(lines)
    path.write_bytes(new.encode())
```

- [x] **Step 4:** `git grep -n -i -E 'musify|com\.example|spotify' -- ':!docs/plans'`. Expected: exactly two lines: the rule in `CONTRIBUTING.md` not to use Spotify's name, and "not affiliated with Spotify" in `README.md`.
- [x] **Step 5:** The demo song's own tags, without encoding it again. From `Offstream/app/src/main/res/raw/`:
  `ffmpeg -i demo_song.mp3 -c copy -metadata artist=Offstream -metadata album="Offstream demo" new.mp3 && mv new.mp3 demo_song.mp3`.
  `ffmpeg -v error -i demo_song.mp3 -map 0:a -c copy -f md5 -` must still print `256669244f23d1cc79efbef8ed683119`. The demo video doesn't show the name.
- [x] **Step 6:** Write the failing test in `userdata/BackupTest.kt`:

```kotlin
/** The app was called Musify before, and those backups are the only way to bring its data here. */
@Test fun backupsOfMusify_canBeRestored() {
    val old = writeBackup(user, settings, 1).decodeToString().replace(""""app":"offstream"""", """"app":"musify"""")
    assertEquals(user, (read(old) as BackupResult.Ok).backup.user)
    assertEquals(BackupResult.TooNew, read("""{"app":"musify","format":2}"""))
    assertTrue(writeBackup(user, settings, 1).decodeToString().startsWith("""{"app":"offstream""""))
}
```

- [x] **Step 7:** `./gradlew :app:testDebugUnitTest --tests '*BackupTest'`. Expected: only `backupsOfMusify_canBeRestored` fails, with a `ClassCastException` from `NotABackup`.
- [x] **Step 8:** In `Backup.kt`, add `OLD_APP` and let `readBackup` accept either name. Run it again. Expected: PASS.
- [x] **Step 9:** Delete the old build output, which still has the old package: `rm -rf Offstream/build Offstream/app/build Offstream/.gradle/configuration-cache`. Run the four Gradle tasks from the constraints. Expected: they succeed, with 0 lint errors.
- [x] **Step 10: Commit** `refactor: rename Musify to Offstream`

### Task 2: Pictures and docs

- [x] **Step 1:** On the emulator, `./gradlew :app:connectedDebugAndroidTest`. Expected: only `ScreenPicturesTest` fails, and only for `edit-album`, `home`, `import-playlists`, `onboarding` and `restore-an-edit`, the five pictures that show the name. `ScreensTest` passes, so nothing is cut off. Any other picture means that something else changed: find out why.
- [x] **Step 2:** `tools/screens.sh record`, look at the five new pictures, then `tools/screens.sh check`. Expected: `OK`. `git status` lists no other picture.
- [x] **Step 3:** Take the five README screenshots that show the name again, with the same content and window as now: `home`, `onboarding`, `playlist`, `queue` and `tablet`.
- [x] **Step 4:** `git rm -r Screenshots`, and take out the sentence about it in `README.md` and its line in the tree in `docs/CODEBASE.md`.
- [x] **Step 5:** By hand, with `last_updated` set to the day:
  - `docs/CODEBASE.md`: line up the tree again, because the new folder name is longer.
  - `docs/ARCHITECTURE.md`: a row in "Key design decisions": Offstream reads backups that say `musify`, because the app had that name until plan 8.
  - `docs/FEATURES.md`, "Backup and a new phone": a backup from Musify, the app's old name, can be restored too.
  - `README.md`: a line for this plan in the roadmap. "Uses its own brand" and "not affiliated with Spotify" stay.
  - `CLAUDE.md`: the app was called Musify until plan 8, and plans 1 to 7 still say so.
- [x] **Step 6: Commit** `docs: new name in the pictures and docs, and remove the 2021 screenshots`

### Task 3: Does the data come along?

On the emulator, with the files of `tools/make-test-media.sh --push`.

- [x] **Step 1:** Install `musify.apk` from Task 1. If an older Musify is there, `adb install -r` keeps its data. Make a playlist with two songs and a video, like a song, play one for 30 s, turn crossfade on, and save a backup with Settings, **Back up**.
- [x] **Step 2:** `./gradlew :app:installDebug`. Expected: both apps are there. Play a song in each in turn and add both widgets. Each shows its own song and cover.
- [x] **Step 3:** In Offstream, **Restore** the file from Step 1. Expected: the playlist, the like, the play count and crossfade are there, and no song is missing. Restore it a second time. Expected: nothing doubles.
- [x] **Step 4:** Sign a copy of the release APK with the debug key (`apksigner sign --ks ~/.android/debug.keystore`), install it over the debug build, start it, and play the demo song and the demo video.
- [x] **Step 5:** Fix what this finds, with a test first, and commit it. Mark this plan's steps.

### Task 4: The design canvas

- [x] **Step 1:** Read `SKILL.md` of the canvas, then every `project/*.dc.html` and `project/canvas.json`. List the frames that say Musify.
- [x] **Step 2:** Replace the name in those files only, with "an" where needed, and publish them to the same canvas with the title "Offstream app screens". The sheet is now "Offstream design system".
- [x] **Step 3:** Look at the changed frames. Expected: the longer name fits everywhere.

### Task 5: GitHub

**Only with the user's OK, because it is public.** From the repository root.

- [x] **Step 1:** Merge `rename-to-offstream` into `main` and push.
- [x] **Step 2:** `gh repo rename Android-Offstream -R skystone1000/Android-Spotify-Clone --yes`
- [x] **Step 3:** `git remote set-url origin git@github.com:skystone1000/Android-Offstream.git`, then `gh repo edit skystone1000/Android-Offstream --description "Offline music and video player for Android, in Kotlin and Jetpack Compose"`
- [x] **Step 4:** Check: `git fetch` works. `git ls-remote git@github.com:skystone1000/Android-Spotify-Clone.git HEAD` prints the same commit as `git rev-parse origin/main`. The README on the web shows its pictures.
- [x] **Step 5:** Never create a repository called `Android-Spotify-Clone` again: that ends the redirect.

### Task 6: On this computer

Steps 1 and 2 need Android Studio closed, and Claude's session closed or moved along, because both have the folder open.

- [x] **Step 1:** `mv ~/Documents/git/Android-Spotify-Clone ~/Documents/git/Android-Offstream`, then open `Offstream/` in Android Studio.
- [x] **Step 2:** Claude's memory of this project is kept by folder, so copy it. Older sessions stay under the old folder.

```bash
P=~/.claude/projects/-Users-skystone1000-Documents-git-Android; mkdir -p $P-Offstream && cp -R $P-Spotify-Clone/memory $P-Offstream/
```

- [x] **Step 3:** Update the memory about the canvas to its new title. Done before the copy, so Step 2 takes it along.
- [x] **Step 4:** On the user's own phone: back up in Musify (Settings, **Back up**), install Offstream, restore, check, and only then uninstall Musify. The widget has to be added again. Done on the user's tablet without a backup: its Musify was from 2026-12-20, before the app saved anything. The two notes below are for any other device.
  - **No Back up in Musify's Settings?** It only came on 2026-12-23. Then update Musify first, which keeps its data: from this repository's folder, `adb install -r Offstream/tools/out/musify.apk`. That is the last Musify, built from `7b92be6`. It isn't in Git, but can be built from that commit again.
  - **"Signatures do not match"?** Then that Musify was built on another computer. Build `7b92be6` there and update from it. **Never uninstall Musify first:** that deletes the likes, playlists and play counts.
- [x] **Step 5:** Set this plan to `completed`.

## Left for later

- **Before publishing in a store:** search the trademark registers of India, the US and the EU (B-64), and set up a signed release build (B-29). Both belong to publishing, not to this rename.
- **A license** (B-30) and **automatic checks on GitHub** (B-27) stay in the [backlog](../BACKLOG.md).
