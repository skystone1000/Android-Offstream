---
title: Backup and move - playlists and likes that survive a new phone
status: completed
last_updated: 2026-12-23
scope: Keeps playlists, likes and history when files get new ids, saves them to a backup file, moves them to a new phone, reads and writes playlist files, and adds picture tests for every screen. Covers B-57, B-28, and the new rows B-62 and B-63. All offline. Everything else stays in docs/BACKLOG.md.
---

# Backup and Move Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** What the user made in Musify (playlists, likes, play counts) can be saved to a file, moved to a new phone, and exchanged with other players, and still finds the right songs.

**Architecture:** Next to each id it stores, Musify also stores which file that was: folder, name, title, artist and length. When MediaStore says that its ids start over, or
when the data comes from a backup, one plain function looks every file up again and replaces the ids. Backup, restore, Android's own transfer to a new phone, and playlist files all use that function.

**Tech Stack:** what the app has now. **No new library and no new permission.**

**Spec:** the [Spec](#spec) section below, and the listed rows of [BACKLOG.md](../BACKLOG.md).

## Spec

### Where these features come from

Plan 6 built the last missing features of the backlog that work without internet. So this set mixes two sources:

| Row | What | Source |
|---|---|---|
| B-57 | Keep playlists when files get new ids | Backlog |
| B-28 | Picture tests for the screens | Backlog, project work |
| B-62 | Back up, restore, and move to a new phone | **New.** It builds on B-57. Today a new phone or a reinstall loses everything. |
| B-63 | Import and export playlist files (`.m3u`, `.m3u8`) | **New.** Other players use these files, and it needs the same lookup. |

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | What goes in this set | The four rows above. The [last section](#left-for-later) says why the rest waits. |
| D2 | What a backup holds | Likes, playlists, saved albums and artists, play counts, recently played, places in videos, and the settings. **Not** the songs themselves, the last queue, or subtitle files the user picked (the permission to read them can't be moved). |
| D3 | What restoring does | It **adds** the backup to what is there. Nothing is deleted, and doing it twice changes nothing more. Only the settings are replaced. |
| D4 | How a song is recognised | The same folder and name. Otherwise the same name, title, artist and length, but only if exactly one file has them. Otherwise it waits, and appears when the file arrives. |
| D5 | Songs that aren't on the phone | The playlist says "3 songs aren't on this phone". Its `…` menu can remove them. |
| D6 | Android's own transfer to a new phone | **On**, for Android 12 and newer. **Google's cloud backup stays off**, so nothing leaves the phone without the user doing it. |
| D7 | Where it is in the app | Settings, a new section "Your data": Back up, Restore, Import playlists. Exporting is in a playlist's `…` menu. |

### What was tested before writing this

Checked on 2026-12-23 on the Android 16 emulator, in a throwaway copy of Musify:

- **MediaStore says when its ids may have changed.** `MediaStore.getVersion` stayed the same between starts and after an app update. It changed after MediaStore's data was wiped, and after Musify was uninstalled and installed again.
- **The ids themselves survived the wipe again,** so B-57 still can't be provoked on Android 16. Moving to another phone always changes them, and the tests can do that with a changed backup file.
- **Name, size and length don't identify a song:** six of the 15 test songs share size and length with another one. That's why D4 also compares title and artist.
- **Android's transfer works:** with Android's own test transport, likes were back after uninstalling and installing. With the cloud rules, the same backup was refused, as intended.
- **Android 16 shows `.m3u` and `.m3u8` files** to an app with access to music, and lets it read them. So Musify can list them, without a file picker.
- **Pictures of the screens repeat exactly:** 20 of 21 pages were the same to the pixel in two runs. Home was photographed too early. All 21 take 16 s and 2.9 MB at full size.
- **Not tested yet:** the full path of a song on a memory card (Task 5 writes it into playlist files), pictures after a cold start of the emulator, a real second phone, and Android 15 and older.

## Global Constraints

- Every Gradle command runs from `Musify/`. minSdk 26, target 37, JDK 17. No new dependency.
- No `INTERNET` permission and no other new permission.
- **No step may lose a like or a playlist.** What can't be found is kept and tried again after each scan.
- `userdata.json`, `queue.json`, `place.json` and the settings of the current version must still load. New fields have defaults.
- Old Android versions: only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`.
- Design first, in the existing canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw),
  following its `Components` sheet. Never a new artifact.
- Theme tokens and existing components only. Screens stay stateless; wiring is in `MusifyApp.kt` and `MusifySheets.kt`. A new page or sheet needs a line in the lists of Task 2.
- Original content only, and no other service's name or branding.
- A finished task deletes its BACKLOG row and updates the affected docs and their `last_updated`, in the same commit.
- Few commits: one at each **Commit** line. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
  must succeed before each. Work on a branch `backup-and-move`. Don't push or merge without being asked.
- Paths below start at `Musify/app/src/main/java/com/example/musify/`, unit tests at `Musify/app/src/test/java/com/example/musify/`, and emulator tests at `Musify/app/src/androidTest/java/com/example/musify/`.

## Review Focus

1. **An old id now belongs to another song,** as on every new phone. Expected: the playlist never shows the wrong song, not even for a moment, also when two songs swap ids. Tests: Task 3.
2. **Restoring before the music is copied,** or before access is allowed. Expected: nothing is lost, and the songs appear after the next scan. Tests: Tasks 3 and 4.
3. **A file that isn't a backup,** is cut in half, is huge, or comes from a newer Musify. Expected: a message, and nothing changes. Tests: Task 4.
4. **Playlist files from Windows:** `\` in paths, drive letters, old encodings, web addresses, thousands of lines. Expected: what is on the phone is found, and the message says how many weren't. Tests: Task 5.
5. **A large library:** 10,000 songs with 5,000 played ones. Expected: matching takes under a second, off the main thread, and `userdata.json` can still be saved every 5 s while a video plays. Tests: Task 3.

## File Structure

| File | Responsibility | Task |
|---|---|---|
| `ScreenCatalog.kt`, `ScreenPicturesTest.kt` (new, emulator tests), `tools/screens.sh` (new) | Every page and sheet in one list; comparing their pictures; making new ones | 2 |
| `userdata/StoredFiles.kt` (new), `UserData.kt`, `UserDataOps.kt` | Which file an id stands for, and finding it again. No Android types. | 3 |
| `media/LocalMediaLibrary.kt`, `AppContainer.kt`, `playback/SessionRepository.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`, `media/MediaIndex.kt`, `data/LocalMusicRepository.kt` | Running it after each scan | 3 |
| `userdata/Backup.kt` (new) | The backup file, and merging it. No Android types. | 4 |
| `BackupActions.kt` (new), `res/xml/data_extraction_rules.xml`, `res/xml/backup_rules.xml` (new), `settings/Settings.kt` | Android's file dialogs, and the transfer to a new phone | 4 |
| `media/M3u.kt` (new), `PlaylistFiles.kt` (new), `ui/components/ImportPlaylistsSheet.kt` (new) | Reading and writing playlist files, and choosing them | 5 |

---

## Milestone A: Before anything changes

### Task 1: Designs

- [x] **Step 1:** Update the existing canvas. Add frames for: "Your data" in Settings, the restore question with its numbers, a playlist with missing songs, its `…` menu with "Save as a file" and "Remove 3 missing songs", the import sheet with files and without any, and the import sheet at 200 % text.
- [x] **Step 2:** Use the rows, sheets and dialogs of the `Components` sheet. Only the line for missing songs is new; add it there.
- [x] **Step 3:** Show it to the user and wait for their OK.

### Task 2: Pictures of every screen

**Files:** Create `ScreenCatalog.kt`, `ScreenPicturesTest.kt`, `Musify/tools/screens.sh`, pictures in `Musify/app/src/androidTest/assets/screens/`. Modify `ScreensTest.kt`

**Interfaces — Produces:** `object ScreenCatalog { val pages: Map<String, @Composable () -> Unit>; val sheets: Map<String, @Composable () -> Unit> }`, moved out of `ScreensTest`, which uses it too; `fun difference(expected: Bitmap, actual: Bitmap): Float`, the share of pixels that differ by more than 16 of 255 in any color

- [x] **Step 1:** Move the two lists. Run `ScreensTest`. Expected: PASS, with as many tests as before.
- [x] **Step 2: Write the test.** `pages_lookAsBefore` and `sheets_lookAsBefore` draw each screen in the `PHONE` window with the test clock stopped, wait until two pictures in a row are the same (at most 5 s), and compare at half size. More than 0.01 % different pixels, or a missing picture, is a fault. All faults are listed at once, and each new picture is kept beside its difference. On any Android version other than 16 the test is skipped, because fonts and drawing differ.
- [x] **Step 3:** Run it. Expected: FAIL, "no picture" for every screen.
- [x] **Step 4:** `tools/screens.sh record` runs the test with the argument `record=true` through `adb shell am instrument`, and pulls the pictures into the assets. (`connectedDebugAndroidTest` would delete them with the app.) `tools/screens.sh check` compares, and puts pictures that differ in `tools/out/screens/`.
- [x] **Step 5:** Record, then check twice, once after a cold start of the emulator. Expected: PASS, and all pictures together under 2 MB. Change one color in `Color.kt` and check. Expected: FAIL. Change it back. (Done with the color of small arrows: 0.09 % of the pixels, so the first limit of 0.1 % was too lenient.)
- [x] **Step 6:** Look at every picture once. No real names or artwork may be in them.

**Commit:** `test: compare pictures of every screen` (deletes B-28)

---

## Milestone B: Your data

### Task 3: Knowing files, not only ids

**Files:** Create `userdata/StoredFiles.kt`. Modify `userdata/UserData.kt`, `UserDataOps.kt`, `media/LocalMediaLibrary.kt`, `AppContainer.kt`, `playback/SessionRepository.kt`, `playback/PlaybackService.kt`, `player/PlayerViewModel.kt`, `media/MediaIndex.kt`, `data/LocalMusicRepository.kt`, `data/model/Models.kt`, `ui/screens/collection/CollectionScreen.kt`, `ui/components/Sheets.kt`, `MusifySheets.kt`. Test: `userdata/StoredFilesTest.kt`, `UserDataSerializerTest.kt`, `data/LocalMusicRepositoryTest.kt`

**Interfaces — Produces:**
- `@Serializable data class StoredFile(val folder: String, val name: String, val title: String, val artist: String, val durationMs: Long)`
- `@Serializable data class StoredGroup(val title: String, val artist: String)`: an album, or an artist with an empty title
- `UserData.files: Map<String, StoredFile>`, `UserData.groups: Map<String, StoredGroup>` and `UserData.mediaVersion: String`, by default empty
- `class PhoneFiles(val version: String, files: Map<String, StoredFile>, groups: Map<String, StoredGroup>)` with `fun find(isVideo: Boolean, file: StoredFile): String?`; `LocalMediaLibrary.files: StateFlow<PhoneFiles?>`, made from **all** rows of a scan, also hidden ones
- `fun UserData.matched(phone: PhoneFiles, trustIds: Boolean = mediaVersion.isEmpty() || mediaVersion == phone.version): UserData`
- `fun waitingId(isVideo: Boolean, file: StoredFile): String`: `"xt:Music/a.mp3"` or `"xv:…"`, for a file that isn't on the phone
- `fun MediaIndex.isMissing(id: String): Boolean`: neither shown nor hidden, although Musify may read all files of that kind; `MediaCollection.missing: Int = 0`; `fun UserData.removeMissing(playlistId: String, isMissing: (String) -> Boolean): UserData`

- [x] **Step 1: Write the failing tests.**

```kotlin
// matched, ids trusted: every id in likes, playlists, play counts and video places gets its file in `files`; ids that nothing uses lose theirs;
//   a renamed or moved file with the same id updates its entry; a file that isn't there keeps its id and entry
// matched, ids not trusted:
//   sameFolderAndName_getsTheNewId
//   swappedIds_areSwapped: t1 is now t2 and t2 is now t1, in a playlist, in play counts and in likes
//   movedToAnotherFolder_isFound: same name, title, artist and length; two such files: neither is taken, the id becomes waitingId(...)
//   sameNameButAnotherSong_isNotTaken: "track01.mp3" in another folder with another title
//   songAndVideoWithTheSameName_stayApart
//   notOnThePhone_waits, and the next matched() with that file gives it its new id, at the same place in the playlist
//   twoOldIdsForOneFile: once in the playlist; the higher play count
//   noFileKnown: an id without an entry is dropped, because it could mean any song now
//   albums and artists follow by title and artist; folders "f:", genres "g:" and playlists "p" stay
//   the demo pair t-1 and v-1 always stays
// matched twice gives the same object (assertSame), so that nothing is saved without a reason
// matched_isFast: 10,000 files and 5,000 play counts in under 1 s; writing and reading that UserData with UserDataSerializer in under 200 ms
// aFileOfTheCurrentVersion_stillLoads (without the new fields), and its ids are trusted
// repository: a playlist with 2 of 5 songs away has missing == 2; a song in a hidden folder isn't missing
// with access to music only, or to some videos, no video is missing, and removeMissing keeps them all
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*StoredFilesTest'`. Expected: compilation fails on `StoredFile`. Implement. `matched` first makes one map from old to new ids and then replaces all of them in one go, never one after the other.
- [x] **Step 3:** Wire it. After each scan with access to media, `AppContainer` saves `userData.update { matched(files) }`. Until that is saved, `AppContainer.repository` applies the same `matched` itself, so no screen, car or widget ever sees a wrong song. A failed `getVersion` or a scan without access changes nothing.
- [x] **Step 4:** Subtitle files the user picked: when ids aren't trusted, keep only those that `contentResolver.persistedUriPermissions` still allows.
- [x] **Step 5:** The last queue: `StoredQueue.mediaVersion: String = ""`, written by `save`. When it differs, only songs whose id still has the same title and artist are kept. Three places read the queue today (`AppContainer.lastSession`, `PlaybackService` and `PlayerViewModel` call `session.load()`), so this check goes in one new `AppContainer.savedSession()` that all three use.
- [x] **Step 6:** A playlist's page shows "3 songs aren't on this phone" under its subtitle. Its `…` menu has "Remove 3 missing songs", after a question. Hidden songs don't count as missing, and neither do files that Musify has no access to: removing those would delete them from the playlist for good.
- [x] **Step 7:** Run all unit tests and `ScreensTest`. Expected: PASS. On the emulator: like songs and make a playlist; then change `userdata.json` with `run-as` so that `mediaVersion` is another one and two ids are swapped, and start Musify. Expected: the right songs, in the right order. Move a song to another folder while Musify is closed. Expected: still in the playlist.

**Commit:** `feat: playlists and likes find their files again` (deletes B-57)

### Task 4: Backup, restore and a new phone

**Files:** Create `userdata/Backup.kt`, `BackupActions.kt`, `res/xml/backup_rules.xml`. Modify `res/xml/data_extraction_rules.xml`, `AndroidManifest.xml`, `settings/Settings.kt`, `AppContainer.kt`, `ui/screens/settings/SettingsScreen.kt`, `MusifySheets.kt`, `MusifyApp.kt`. Test: `userdata/BackupTest.kt`, `settings/SettingsMappingTest.kt`

**Interfaces:**
- Consumes: Task 3.
- Produces: `@Serializable data class Backup(val app: String = "musify", val format: Int = 1, val createdAtMs: Long, val user: UserData, val settings: Settings)`; `fun writeBackup(user: UserData, settings: Settings, nowMs: Long): ByteArray`; `fun readBackup(input: InputStream): BackupResult`; `sealed interface BackupResult { data class Ok(val backup: Backup); data object NotABackup; data object TooNew }`; `fun UserData.plus(backup: UserData): UserData`; `data class RestoreSummary(val playlists: Int, val liked: Int, val missing: Int)`; `AppSheet.Restore`

- [x] **Step 1: Write the failing tests.**

```kotlin
// writeBackup, then readBackup: the same data, without `subtitles`; the settings too
// readBackup: a text file, a picture, half a backup, an empty file, JSON without app = "musify": NotABackup; format = 2: TooNew; more than 50 MB: NotABackup, without reading on
// restore_onAnotherPhone: backup.user.matched(phone, trustIds = false), then plus: the right songs, and the others wait
// plus: likes and saved items: ours first, then theirs that we don't have; a playlist with the same id: ours, then their songs that it lacks, and our name;
//   other playlists are added; the higher play count; our place in a video wins; recents at most 20
// plus_twice_changesNothing, and plus an empty backup too
// nothingIsLost: for 100 random pairs, every like and playlist entry of both is in the result
// settings: a new phone doesn't think that the user has turned the media permission down
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*BackupTest' --tests '*SettingsMappingTest'`. Expected: compilation fails on `writeBackup`. Implement.
- [x] **Step 3:** `askedForMedia` moves out of `Settings` into a small store of its own, `device.preferences_pb`, which is neither in backups nor transferred. Users who turned the permission down for good see "Allow access" once more after this update instead of "Open settings"; that is fine.
- [x] **Step 4:** Settings, "Your data": **Back up** opens `ACTION_CREATE_DOCUMENT` with the name `Musify backup 2026-12-23.json`. **Restore** opens `ACTION_OPEN_DOCUMENT`, then asks: "Restore this backup? From 23 December 2026: 4 playlists and 120 liked. 3 songs aren't on this phone yet. What you have now stays, only your settings are replaced." Both call `beforeOwnScreen()` like the subtitle picker, run in `AppContainer.scope`, and survive Android ending the app behind its dialog.
- [x] **Step 5:** Messages: "Backup saved", "Restored", "This isn't a Musify backup", "This backup is from a newer version of Musify", "Couldn't save. Is the storage full?". A backup that failed halfway is deleted again.
- [x] **Step 6:** Android's transfer: `allowBackup="true"`. In `data_extraction_rules.xml`, `cloud-backup` excludes everything as today, and `device-transfer` includes only `datastore/userdata.json` and `datastore/settings.preferences_pb`. **Android 11 and older would also turn on the cloud backup**, so `android:fullBackupContent="@xml/backup_rules"` excludes everything there.
- [x] **Step 7:** Run unit tests. Expected: PASS. On the emulator with the release build:
  - Back up, clear the app's data, restore. Expected: the same playlists, likes, counts and settings.
  - Restore before allowing access, and with half of the songs moved away. Expected: the count of missing songs; they appear when they are back.
  - With the debug build, `bmgr` with the local transport and `is_device_transfer=true`, then uninstall, install and restore. Expected: everything is there, and the first start asks for access. With `is_device_transfer=false`. Expected: nothing is saved. Put the emulator's backup settings back afterwards.

**Commit:** `feat: back up, restore and move to a new phone` (deletes B-62)

### Task 5: Playlist files

**Files:** Create `media/M3u.kt`, `PlaylistFiles.kt`, `ui/components/ImportPlaylistsSheet.kt`. Modify `media/MediaStoreScanner.kt`, `ui/components/Sheets.kt`, `MusifySheets.kt`, `ui/screens/settings/SettingsScreen.kt`. Test: `media/M3uTest.kt`

**Interfaces:**
- Consumes: Task 3.
- Produces: `data class M3uEntry(val path: String, val title: String? = null, val artist: String? = null, val durationMs: Long = 0)`; `fun parseM3u(bytes: ByteArray): List<M3uEntry>`; `fun writeM3u(name: String, entries: List<M3uEntry>): String`; `fun PhoneFiles.findPath(path: String, playlistFolder: String?): String?`; `data class PlaylistFile(val uri: String, val name: String, val folder: String)`; `suspend fun MediaStoreScanner.playlistFiles(): List<PlaylistFile>`; `ItemActions.onExport: (() -> Unit)?`

- [x] **Step 1: Write the failing tests.**

```kotlin
// parseM3u: "#EXTINF:215,Artist - Title" belongs to the next path; other # lines and empty lines are skipped; \r\n and a byte order mark
// parseM3u: bytes that aren't valid UTF-8 are read as Windows-1252 ("Caf\u00e9.mp3")
// findPath, playlist in "Music/Lists/": "../Rock/a.mp3" is "Music/Rock/a.mp3"; "a.mp3" is "Music/Lists/a.mp3"
//   "/storage/emulated/0/Music/Rock/a.mp3", "D:\\Music\\Rock\\a.mp3" and "file:///x/Music/Rock/a%20b.mp3": the file whose folders fit furthest from the end
//   two files that fit equally well: null; "a.mp3" alone when only one file has that name: that one; letter case doesn't matter
//   "https://example.com/a.mp3": null
// writeM3u, then parseM3u and findPath: the same songs in the same order, also "Ünïcode ♪ 日本語.mp3", "#1 hit.mp3" and a title with a line break
// 10,000 lines against 10,000 songs in under 1 s
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*M3uTest'`. Expected: compilation fails on `parseM3u`. Implement.
- [x] **Step 3:** Import: "Import playlists" in Settings opens a sheet with the playlist files on the phone, by name and folder, and "Choose another file…", which opens Android's picker. A tap makes a playlist with the file's name: "Added “Road trip” with 12 songs. 2 weren't found." If none are found, no playlist is made, and the message says so. A file over 5 MB is refused.
- [x] **Step 4:** Export: "Save as a file" for playlists and Liked opens `ACTION_CREATE_DOCUMENT` with `<name>.m3u8`. It is UTF-8 with `#EXTM3U` and `#EXTINF`, and has the full path of each file. MediaStore's `DATA` column gives the path at that moment. Songs that are missing are left out, and the message says how many.
- [x] **Step 5:** Add the sheet to `ScreenCatalog`, and record its picture. Run all tests. Expected: PASS. On the emulator: export a playlist with songs and a video to `Music/`, delete the playlist, and import the file. Expected: the same list. Import a file made on a computer with `\` paths. If VLC isn't on the emulator, say that other players weren't tried.

**Commit:** `feat: import and export playlist files` (deletes B-63)

### Task 6: Finish

- [x] **Step 1:** Go through [FEATURES.md](../FEATURES.md) on the emulator with the release build, old features included. Update from the current version, not only a fresh install. Expected: all playlists, likes, settings and the last queue are still there.
- [x] **Step 2:** Check that the BACKLOG rows are right, and ARCHITECTURE (ids and files, backup rules, the new store), CODEBASE (the new files, `tools/screens.sh`, "a new page needs a picture"), FEATURES, README and CLAUDE.md. Set this plan's `status` to `completed`.
- [x] **Step 3:** Have a subagent review the whole branch in detail, then fix everything it finds.

**Commit:** `docs: finish plan 7` together with the review fixes.

---

## Left for later

| Rows | Why not now |
|---|---|
| B-01 to B-05, B-07 to B-12 | Need internet, an account or a network connection to another device, or only make sense with them |
| B-29 signed release and baseline profile | Signing needs the user's own key. A baseline profile needs new libraries, and whether it helps can only be measured on a real phone. |
| B-27 GitHub checks | Run on GitHub, so they need internet. The picture tests of Task 2 could run there later. |
| B-53 to B-55 other Android versions | Put off by the user |
| B-30 license | The user's choice |
| B-61 Android Auto in a car | Needs the user's phone and car, or a download |
