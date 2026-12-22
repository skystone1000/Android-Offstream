---
title: Adaptive and accessible - tablets, sideways phones, large text and a mini player that grows
status: completed
last_updated: 2026-12-23
scope: The next set of backlog features, all of them working without internet. Makes every screen fit tablets, foldables and sideways phones, makes the app usable with large text and TalkBack, lets the mini player grow into Now Playing, and adds screen tests that keep it so. Covers B-23, B-24, B-26 and the screen tests of B-28. Everything else stays in docs/BACKLOG.md.
---

# Adaptive and Accessible Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Every screen works on every shape of phone and tablet, for people who need large text or TalkBack, and opening the player feels like one movement.

**Architecture:** Pure functions turn a window's size and text scale into a layout (`ui/layout/WindowLayout.kt`). The shell
shows its tabs in a bottom bar or a side bar, and tells the screens how much room to leave. Screens stay the same
composables and only arrange themselves differently. The mini player and Now Playing share their cover and background in
one `SharedTransitionLayout`. Screen tests draw the real screens at every size and text scale, on the one emulator.

**Tech Stack:** what the app has now, plus two libraries **for tests only** (D8). Nothing is added to the app itself.

**Spec:** the [Spec](#spec) section below, and the listed rows of [BACKLOG.md](../BACKLOG.md).

## Spec

### Decisions

Each has a default, and the plan is written for the defaults.

| Id | Question | Default |
|---|---|---|
| D1 | What goes in this set | B-23, B-24, B-26, and the screen tests of B-28. The [last section](#left-for-later) says why the rest waits. |
| D2 | Navigation in a wide window | From **600 dp** wide the four tabs move from the bottom to a **bar on the left**. That is tablets, unfolded foldables, and phones held sideways, where the bars now take half the screen. |
| D3 | Now Playing sideways | Cover on the left, title and controls on the right, lyrics card below the controls. The play button is always visible without scrolling. |
| D4 | Two screens side by side on tablets | **No.** Lists get more columns, and album pages put the cover beside the title. A list next to an open album, or a player that is always visible, would be a different way to navigate. |
| D5 | What grows out of the mini player | **Songs only:** cover and background grow into Now Playing, and shrink back with the back gesture. Videos, Queue and Lyrics keep sliding up. |
| D6 | How large text may get | Everything follows Android's setting up to **200%**, except the tab labels, which stop at 130% as Android's own do. |
| D7 | Foldables | Unfolded counts as a wide window. No special layout for a half-folded phone standing on a table. |
| D8 | New libraries | Two, for tests only: Google's accessibility checks for Compose, and a newer Espresso (3.7.0), because the one Compose brings doesn't run on Android 16. Neither is in the app that people install. |

### What was seen and tested before writing this

Checked on 2026-12-23 on the Android 16 emulator, with the current app at other sizes and in a throwaway copy:

- **Now Playing is hard to use sideways and on tablets.** The cover is as wide as the window, so the title, seek bar and play
  button are below the screen. A test that looks for the pause button at 844×390 fails today.
- **Sideways with Android's three buttons, the back button covers Musify's play button.** The app leaves no room at the sides.
- **Lists** are one long column on a tablet, and two huge videos fill its Videos tab.
- **At 200% text:** "Your Library" becomes "Your", the hint in the search field and the artist in the mini player are cut off, and
  songs in an album run into each other. These parts have a fixed height.
- **Touch targets:** filter chips have 40 dp, small outline buttons 44, the header's buttons 43 because the chips below overlap them, and the artist's name in
  Now Playing 47. Android asks for 48. The seek bar is 24 dp high. Every button has a label.
- **Contrast:** all text colors have at least 4.5:1. Only the thin outline of chips and buttons is too faint, 2.8:1 instead of 3:1.
- **The growing mini player works** across Navigation 3 and the shell, although the mini player isn't part of the navigation: opening,
  closing, holding the back gesture halfway (Now Playing shrinks under the finger), letting go, and cancelling.
- **Screen tests at any size and text scale work** without changing the emulator (`DeviceConfigurationOverride`), 7 tests in 9 s.
  Google's checks found the same small touch targets by themselves. They don't notice text that is cut off, so the tests check that separately.
- **Not tested yet:** the side bar itself, the video player beside its details, and TalkBack by ear.

## Global Constraints

- Every Gradle command runs from `Musify/`. minSdk 26, target 37, JDK 17.
- No `INTERNET` permission, no other new permission, no new dependency in the app. Test-only: `androidx.compose.ui:ui-test-junit4-accessibility` (version from the Compose BOM) and `androidx.test.espresso:espresso-core:3.7.0`.
- **An upright phone at 100% text looks as it does today**, apart from the chips' outline and touch areas, and a slightly smaller cover in Now Playing on short phones (331 instead of 363 dp at 411×731), so that play is always visible.
- Stored files and ids don't change. Playback code isn't touched.
- Old Android versions: only report Android 16 as tested. "The emulator" is `Medium_Phone_API_36.1`; reset `wm size`, `wm density`, `font_scale` and rotation after each use.
- Design first, in the existing canvas "Musify app screens" (https://claude.ai/artifact/L1vg8fonbBkeF3s79VLPgw),
  following its `Components` sheet. Never a new artifact.
- Theme tokens and existing components only. Screens stay stateless; wiring is in `MusifyApp.kt` and `MusifySheets.kt`.
- Original content only, and no other service's name or branding.
- A finished task deletes its BACKLOG row and updates the affected docs and their `last_updated`, in the same commit.
- Few commits: one at each **Commit** line. `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:assembleRelease`
  must succeed before each. Work on a branch `adaptive-and-accessible`. Don't push or merge without being asked.
- Paths below start at `Musify/app/src/main/java/com/example/musify/`, unit tests at `Musify/app/src/test/java/com/example/musify/`, and screen tests at `Musify/app/src/androidTest/java/com/example/musify/`.

## Review Focus

1. **The window changes while something is open:** turning the phone, unfolding, split screen. Expected: the same page, scroll place, open sheet and running
   video, without a restart or a black picture. Test: Task 2 Step 5, and by hand in Tasks 2 and 3.
2. **Small windows, not only big ones.** Split screen can leave 411×400 dp, or 320 wide. Expected: nothing overlaps, and play can be reached. Tests: Tasks 2 and 3.
3. **System parts at the sides:** three-button navigation, a camera cutout on the left or right. Expected: they never cover a button. Tests: Task 2 Step 6.
4. **The player opened or closed in an unusual moment:** a double tap, back during the animation, the song changing or the queue emptying halfway, a cover that isn't loaded yet,
   animations turned off. Expected: one player opens, no flash of the generated cover, no crash. Tests: Task 5.
5. **Long names at 200% text**, in chips, sheets, dialogs and buttons, not only in the lists. Expected: they wrap or end in "…", and buttons stay on the screen. Tests: Task 6.

## File Structure

| File | Responsibility | Task |
|---|---|---|
| `ui/layout/WindowLayout.kt` (new) | The rules: bottom or side bar, player beside or below, cover size, columns | 2, 3, 4 |
| `ui/components/Shell.kt` | `MusifySideBar`, `LocalShellClearance`, mini player that grows with its text | 2, 5, 6 |
| `MusifyApp.kt` | Places the bars, leaves room for them, `SharedTransitionLayout` | 2, 5 |
| `ui/screens/player/*.kt`, `ui/screens/video/VideoPlayerScreen.kt`, `ui/screens/onboarding/OnboardingScreen.kt` | Wide layouts of the full-screen screens | 3 |
| `ui/screens/{home,search,library,videos,browse,collection,artist,settings}/*.kt` | Columns and wide headers | 4 |
| `ui/components/{Rows,Cards,Chips,TopBars,SearchField,Buttons,PlayerControls}.kt`, `ui/theme/Color.kt` | Minimum heights, touch areas, outline color | 6 |
| `ScreensTest.kt` (new, on the emulator) | Every screen, every size, 100% and 200% text, accessibility checks | 2 to 6 |

---

## Milestone A: Every window

### Task 1: Designs

- [x] **Step 1:** Update the existing canvas. Add frames for: Home, Library, an album and Now Playing **sideways** (844×390) and on a **tablet** (1280×800); the video player on a tablet; the side bar; an album and Library at **200% text**; three moments of the mini player growing.
- [x] **Step 2:** Update the `Components` sheet: side bar, the new outline color `#666471`, chip and small button touch areas.
- [x] **Step 3:** Show it to the user and wait for their OK.

### Task 2: Side bar and room for it

**Files:** Create `ui/layout/WindowLayout.kt`, `ScreensTest.kt`. Test: `ui/layout/WindowLayoutTest.kt`. Modify `ui/components/Shell.kt`, `MusifyApp.kt`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, and every user of `ShellBottomClearance`.

**Interfaces — Produces:**
- `fun usesSideBar(widthDp: Float): Boolean`
- `@Composable fun MusifySideBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier)`
- `val LocalShellClearance: ProvidableCompositionLocal<Dp>`: what the mini player and bottom bar cover, measured. Replaces `ShellBottomClearance`.
- In `ScreensTest`: `fun show(size: DpSize, fontScale: Float = 1f, content: @Composable () -> Unit)`; sizes `PHONE` 390×844, `SIDEWAYS` 844×390, `UNFOLDED` 673×841, `TABLET` 1280×800, `SPLIT` 411×400

- [x] **Step 1: Write the failing tests.**

```kotlin
listOf(320f, 411f, 599f).forEach { assertFalse(usesSideBar(it)) }
listOf(600f, 673f, 844f, 1280f).forEach { assertTrue(usesSideBar(it)) }
// ScreensTest: sideBar_showsAllFourTabs: SIDEWAYS at 100% and 200% text, each tab is displayed or can be scrolled to,
//   and the selected one is announced as selected
```

- [x] **Step 2:** Run `./gradlew :app:testDebugUnitTest --tests '*WindowLayoutTest'`. Expected: compilation fails on `usesSideBar`. Implement it.
- [x] **Step 3:** `MusifySideBar`: 80 dp wide, the same icons, labels and colors as `MusifyBottomBar`, `Role.Tab` in a `selectableGroup`. It scrolls if the window is too low.
- [x] **Step 4:** In `MusifyShell`, decide by the window's own width (`BoxWithConstraints`), not the screen's. A small `page<Route.X> { }` around `entry` gives every screen that isn't full-screen the side bar's width as start padding, so `NavDisplay` stays the same one in both layouts. The mini player starts beside the side bar. The snackbar uses `LocalShellClearance`.
- [x] **Step 5:** ScreensTest `turning_keepsTheScrollPlace`: a scrolled Library, the size changes from `PHONE` to `SIDEWAYS`. Expected: the first visible row is still visible.
- [x] **Step 6:** Add `WindowInsets.safeDrawing` at the sides to pages, side bar, mini player and the full-screen players. The background still reaches the edges, and so does the video.
- [x] **Step 7:** Run unit and screen tests. Expected: PASS. On the emulator: turn it on every tab with something playing, an open sheet and an open keyboard, with gestures and with three buttons, in both directions. Expected: nothing is covered and nothing restarts.

### Task 3: Players in a wide window

**Files:** Modify `ui/layout/WindowLayout.kt`, `NowPlayingScreen.kt`, `QueueScreen.kt`, `LyricsScreen.kt`, `VideoPlayerScreen.kt`, `OnboardingScreen.kt`. Test: `WindowLayoutTest.kt`, `ScreensTest.kt`

**Interfaces — Produces:**
- `fun isSideBySide(widthDp: Float, heightDp: Float): Boolean`: at least 600 wide, and wider than high
- `fun stackedCoverSize(widthDp: Float, heightDp: Float, fontScale: Float): Float`

- [x] **Step 1: Write the failing tests.**

```kotlin
assertTrue(isSideBySide(844f, 390f)); assertTrue(isSideBySide(1280f, 800f))
listOf(390f to 844f, 673f to 841f, 800f to 1280f, 411f to 400f).forEach { (w, h) -> assertFalse(isSideBySide(w, h)) }
// The controls need 400 dp, and 100 more at 200% text. Never wider than the window minus 48, nor than 560; at least 160.
assertEquals(342f, stackedCoverSize(390f, 844f, 1f)); assertEquals(342f, stackedCoverSize(390f, 844f, 2f))
assertEquals(441f, stackedCoverSize(673f, 841f, 1f)); assertEquals(240f, stackedCoverSize(360f, 640f, 1f))
assertEquals(560f, stackedCoverSize(800f, 1280f, 1f)); assertEquals(160f, stackedCoverSize(411f, 400f, 1f))
// ScreensTest: nowPlaying_playIsVisible at PHONE, SIDEWAYS, UNFOLDED and TABLET without scrolling; at SPLIT after scrolling
```

- [x] **Step 2:** Run both. Expected: compilation fails, then `nowPlaying_playIsVisible` fails at `SIDEWAYS` with "is not displayed". Implement.
- [x] **Step 3:** Now Playing side by side: the cover is as high as the window allows and at most 45% of its width. The right half scrolls by itself. The lyrics card comes below the controls.
- [x] **Step 4:** Queue and Lyrics stay one column, at most 720 dp wide and centered. Their controls at the bottom follow the same width. In a window under 480 dp high the lyrics keep at least half the height.
- [x] **Step 5:** Video in a window that is side by side **and** at least 480 dp high: the picture takes 62% of the width at the left, the details the rest. Lower windows stay full screen, as today. `VideoArea` must stay the same composable in both layouts, or the picture goes black: give `VideoArea` and `Details` to one custom `Layout` instead of switching between a `Row` and a `Column`.
- [x] **Step 6:** Onboarding side by side: collage on the left, text and button on the right, and the button visible without scrolling at `SIDEWAYS`.
- [x] **Step 7:** Run unit and screen tests. Expected: PASS. On the emulator as a tablet (`wm size 1600x2560`, `wm density 320`) and as a foldable (`wm size 1768x2208`): turn it during a song, a video, full screen and picture-in-picture. Expected: the video never goes black or restarts.

### Task 4: Lists and pages in a wide window

**Files:** Modify `ui/layout/WindowLayout.kt`, `ui/components/Cards.kt`, and `HomeScreen.kt`, `SearchScreen.kt`, `SearchResultsScreen.kt`, `LibraryScreen.kt`, `VideosScreen.kt`, `BrowseScreen.kt`, `CollectionScreen.kt`, `ArtistScreen.kt`, `SettingsScreen.kt`. Test: `WindowLayoutTest.kt`, `ScreensTest.kt`

**Interfaces — Produces:** `fun columns(widthDp: Float, cellDp: Float, atLeast: Int): Int`: as many cells as fit, but at least `atLeast`

- [x] **Step 1: Write the failing tests.**

```kotlin
assertEquals(3, columns(390f, 130f, 3)); assertEquals(3, columns(320f, 130f, 3)); assertEquals(9, columns(1200f, 130f, 3))
assertEquals(2, columns(390f, 240f, 2)); assertEquals(5, columns(1200f, 240f, 2)); assertEquals(1, columns(764f, 420f, 1))
// ScreensTest: album_showsItsFirstSong at SIDEWAYS and TABLET without scrolling
```

- [x] **Step 2:** Run them. Expected: compilation fails on `columns`, then `album_showsItsFirstSong` fails at `SIDEWAYS`. Implement.
- [x] **Step 3:** Columns by the width that is left beside the side bar:

| Where | Cell | At least |
|---|---|---|
| Library grid | 130 | 3 |
| Library and Videos as a list, Browse lists | 420 | 1 |
| Videos grid | 240 | 2 |
| Search tiles | 200 | 2 |
| Home quick picks | 300 | 2 |

  Cards in a grid fill their cell instead of having a fixed width. Today's order of the items stays, row by row.
- [x] **Step 4:** Playlist, album and folder page from 600 dp: cover (160 dp, 208 from 480 dp height) on the left, title, artist, facts and buttons on its right. The artist's picture is at most 45% of the window's height. Settings and its folder list are at most 640 dp wide and centered.
- [x] **Step 5:** Run unit and screen tests. Expected: PASS. Compare each screen with its frame at 844×390 and 1280×800, and an upright phone with the screenshots in `docs/screenshots`. Drag a song to another place in a playlist sideways. Expected: it lands where it was dropped.

**Commit:** `feat: layouts for tablets, foldables and sideways phones` (deletes B-24, updates B-28 to "screenshot tests only")

---

## Milestone B: Movement, text and touch

### Task 5: The mini player grows into Now Playing (B-23)

**Files:** Modify `MusifyApp.kt`, `ui/components/Shell.kt`, `NowPlayingScreen.kt`, `media/ArtworkLoader.kt`. Test: `ScreensTest.kt`

**Interfaces — Produces:** `MiniPlayer(..., coverModifier: Modifier = Modifier)`, `NowPlayingScreen(..., modifier: Modifier = Modifier, coverModifier: Modifier = Modifier)`

- [x] **Step 1:** `SharedTransitionLayout` around the shell. Background: `sharedBounds` with `RemeasureToBounds`. Cover: `sharedElement`. The mini player's side is the shell's `AnimatedVisibility`, Now Playing's is `LocalNavAnimatedContentScope`. For a video, neither modifier is set.
- [x] **Step 2:** Transitions of `NavDisplay`: between a page and Now Playing, `EnterTransition.None` when opening and `ExitTransition.KeepUntilTransitionsFinished` when closing, 300 ms. All other pairs stay as they are.
- [x] **Step 3:** `rememberArtwork` starts with the small cover if only that one is in memory, so the big one doesn't flash its generated cover first.
- [x] **Step 4:** ScreensTest `growingCover_neverShowsTheGeneratedCover` with a paused clock (`mainClock.autoAdvance = false`): the cover's color halfway is the artwork's.
- [x] **Step 5:** Run unit and screen tests. Expected: PASS. On the emulator with animations ten times slower and at normal speed, upright, sideways and with the side bar: open, close with the arrow, with back and with the gesture, cancel the gesture, tap twice quickly, press Next halfway, open from Queue and "open with", and with animations turned off. Expected: as in the frames, and one Now Playing on the stack. Check with `dumpsys gfxinfo` in the release build that opening isn't slower than today's slide.

### Task 6: Large text and touch targets (B-26)

**Files:** Modify `ui/components/{Rows,Cards,Chips,TopBars,SearchField,Buttons,PlayerControls,Shell,Settings,Sheets,PlaylistDialogs}.kt`, `ui/theme/Color.kt`, `NowPlayingScreen.kt`. Test: `ScreensTest.kt`, `ui/theme/`

- [x] **Step 1: Write the failing tests.**

```kotlin
// ScreensTest, every screen and sheet from PreviewData, at PHONE and SIDEWAYS, 100% and 200%:
//   accessibilityChecks_pass: enableAccessibilityChecks(), then onRoot().tryPerformAccessibilityChecks()
//   tabLabels_areWhole, searchHint_andMiniPlayer_areNotCutOff: the text's TextLayoutResult has no vertical overflow
//   songRows_dontTouch: at 200%, 6 dp or more between the texts of two rows
//   seekBar_hasATouchHeightOf48
// Unit test: outline_isVisible: contrast(Outline, Background) >= 3 and contrast(Outline, Surface) >= 3
```

- [x] **Step 2:** Run them. Expected: they fail on the elements listed under [what was seen](#what-was-seen-and-tested-before-writing-this).
- [x] **Step 3:** Fixed heights around text become `heightIn(min = …)` with the same value, plus vertical padding: rows, quick picks, mini player, headers, search field, buttons, chips. Text that must stay on one line ends in "…". Tab labels stop growing at 130%.
- [x] **Step 4:** 48 dp touch areas that don't overlap for chips, small buttons, the artist's name and the seek bar. What is drawn keeps its size. `Outline` becomes `#666471` (3.4:1 on the background, 3.1:1 on surfaces).
- [x] **Step 5:** Run unit and screen tests. Expected: PASS. On the emulator, compare an upright phone at 100% with today's screenshots. Expected: no visible change but the outline; the emulator is tall enough for today's cover size.

### Task 7: TalkBack by hand

- [x] **Step 1:** Turn TalkBack on on the emulator, with its spoken text shown on the screen. Go through: allow access, find a song, play it, open and close Now Playing, seek, like, change the queue's order, make a playlist, play a video, change its subtitles, change a setting.
- [x] **Step 2:** For each screen check: the order makes sense, state is spoken (playing, liked, shuffle, repeat, selected tab), headings can be jumped to, nothing drawn behind the mini player or the player is read, focus isn't lost when a page opens or closes, and video controls don't disappear while they are being read.
- [x] **Step 3:** Fix what is found, each with a screen test where it can be tested. Turn TalkBack off again.

**Commit:** `feat: mini player that grows, large text and TalkBack` (deletes B-23 and B-26)

### Task 8: Finish

- [x] **Step 1:** Go through [FEATURES.md](../FEATURES.md) on the emulator with the release build, upright and sideways, old features included.
- [x] **Step 2:** Check that the BACKLOG rows are right, and ARCHITECTURE (shell, shared elements), CODEBASE (`ui/layout/`, screen tests, how to run them), FEATURES, README and CLAUDE.md. Retake changed screenshots, and add one sideways and one tablet. Set this plan's `status` to `completed`.
- [x] **Step 3:** Have a subagent review the whole branch in detail, then fix everything it finds.

**Commit:** `docs: finish plan 5` together with the review fixes.

---

## Left for later

| Rows | Why not now |
|---|---|
| B-01 to B-05, B-07 to B-12 | Need internet, an account or a network connection to another device, or only make sense with them |
| B-18 crossfade | Needs two complete players that take turns, which touches the queue, notification, sleep timer and equalizer. The largest feature left that works offline, and a good **plan 6**. |
| B-21 edit tags | Writes to the user's own files, and needs a tag-writing library. A mistake there can't be undone. |
| B-28 screenshot tests | Comparing pictures needs a library and one fixed emulator. The screen tests here come first. |
| B-27 GitHub checks, B-29 signed release | Project work, not features. The first runs on GitHub, and the last needs the user's signing key. |
| B-30 license | The user's choice |
| B-53 to B-55 other Android versions, B-57 keep playlists when ids change | Put off by the user; B-57 depends on the older versions |
| B-61 Android Auto in a car | Needs the user's phone and car, or a download |
