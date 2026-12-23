# Contributing to Offstream

Thanks for your interest in improving Offstream. This guide covers how to set up the project, how the code is
organised, and how to get a change merged.

## Ways to help

- **Report a bug.** Open an issue with steps to reproduce it, what you expected, what happened, and your
  device or emulator and Android version. A screenshot or a `logcat` excerpt helps a lot.
- **Suggest a feature.** Open an issue first, so we can agree on the approach before you write code.
  Check [the backlog](docs/BACKLOG.md) to see whether it's already listed or planned.
- **Pick up planned work.** Items in [the backlog](docs/BACKLOG.md) are good places to start. Comment on the matching issue, or open one, so work isn't duplicated.
- **Improve the docs.** Fixes to the README, the docs in `docs/` or KDoc are always welcome.

## Setting up

1. Fork the repository and clone your fork.
2. Open the **`Offstream/`** folder (not the repository root) in Android Studio, or work from the command line:

   ```bash
   cd Offstream
   ./gradlew :app:assembleDebug
   ```

3. You need JDK 17 and an Android SDK with API 37. The Gradle toolchain resolver downloads JDK 17 if it's missing.
4. Run on an emulator or device with API 26 or newer:

   ```bash
   ./gradlew :app:installDebug
   ```

## Making a change

1. Create a branch from `main` with a short, descriptive name, such as `feature/queue-reorder` or `fix/seek-jump`.
2. Keep each pull request to one topic. Smaller pull requests are reviewed faster.
3. Before you push, make sure the app builds, the tests pass and lint reports no errors:

   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
   ```

   Lint currently reports some warnings, mostly false "typo" hits in `res/values/font_certs.xml`.
   Don't add new ones in the code you touch.
4. Put anything that decides something (what plays next, what to store) in a plain function with a unit test. Tests are in
   `app/src/test` and run without an emulator. `ScreensTest` in `app/src/androidTest` checks every page and sheet on one:
   labels, touch areas, contrast and large text.
5. Run the app and try the screens you changed, including system back and switching tabs.
6. If you change the UI, add before-and-after screenshots to the pull request. If a screen in the README
   changes, update its image in `docs/screenshots/` (540 × 1200 PNG).
7. Keep the docs in step with the code. If your change affects the architecture, a module's responsibility or a
   user-facing feature, update only the affected sections of [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md),
   [docs/CODEBASE.md](docs/CODEBASE.md) or [docs/FEATURES.md](docs/FEATURES.md) in the same pull request,
   and bump their `last_updated` date.
8. New plans go in `docs/plans/plan_<N>_<feature-slug>.md` and audits in `docs/audits/audit_<N>_<feature-slug>.md`.
   Continue from the highest `N` in that folder, reuse a feature's slug for a new plan about the same feature,
   and add the YAML front matter (`title`, `status`, `last_updated`, `scope`). [CLAUDE.md](CLAUDE.md) has the full rules.

## Code guidelines

### Kotlin and Compose

- Follow the official [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
  and Android Studio's default formatter.
- Screens take state and callbacks as parameters, and don't create a ViewModel or a `Navigator` themselves.
  `OffstreamApp.kt` wires them together. This keeps screens previewable and testable.
- Give every component in `ui/components` a `modifier: Modifier = Modifier` parameter and apply it to the root element.
- Add a `@Preview` for new components and screens, wrapped in `OffstreamTheme` (screens that need a real
  player, such as Video, are the exception).
- Use `LazyColumn` or `LazyVerticalGrid` for lists. End them with `Spacer(Modifier.height(LocalShellClearance.current))`,
  so content isn't hidden behind the mini player and bottom bar.
- Write user-facing text that a screen reader can announce well: set a `contentDescription` on icon
  buttons, and keep touch targets at least 48 dp.

### Design system

- Use the tokens in `ui/theme`, such as `OffstreamColors`, `MaterialTheme.typography`, `Spacing` and `Radii`,
  instead of hard-coded colors and sizes.
- Reuse what's in `ui/components` before you write a new component. If a pattern appears on two or
  more screens, move it to `ui/components`.
- Keep the brand original. Don't add Spotify's name, logo, green or artwork, or any copyrighted cover art,
  lyrics or audio. Use invented sample data, generated `CoverArt`, or media whose license allows redistribution.

### Where things go

| What | Where |
|---|---|
| A new screen | `ui/screens/<feature>/<Name>Screen.kt`, plus a `Route` in `navigation/Navigator.kt` and a `page<Route.X>` in `OffstreamApp.kt` (`entry<Route.X>` for a full-screen one). Add it to `pages` in `ScreensTest` too |
| A reusable UI piece | `ui/components/` |
| Data models | `data/model/Models.kt` |
| Content for previews | `data/PreviewData.kt` |
| Changes to likes, playlists and history | `userdata/UserDataOps.kt`, with a test |
| Playback behaviour | `playback/PlaybackService.kt` (the player), `player/PlayerViewModel.kt` (what the UI asks of it) |
| A new dependency | `gradle/libs.versions.toml`, then reference it from `app/build.gradle.kts` |

## Commits and pull requests

- Write commit messages in the imperative mood with a short summary line, for example
  `Add drag-to-reorder to the queue`. Explain the why in the body if it isn't obvious.
- In the pull request description, say what changed and why, link the issue (`Closes #12`), and list how
  you tested it (device or emulator, API level).
- A maintainer reviews every pull request. Please respond to comments by pushing new commits; the branch is
  squashed when it's merged.

## Code of conduct

Be respectful and constructive. Critique code, not people, assume good intent, and help newcomers.
Harassment or discriminatory language isn't tolerated in issues, pull requests or reviews.
