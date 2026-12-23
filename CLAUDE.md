# CLAUDE.md

Standing instructions for Claude sessions in this repository. Offstream is a Kotlin + Jetpack Compose Android
app. The Gradle project is in `Offstream/`, and every Gradle command runs from there.

## 1. Read the docs before the code

Before reading any source file, read these three docs in full:

1. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): layers, components, data and control flow, dependencies, design decisions.
2. [docs/CODEBASE.md](docs/CODEBASE.md): what each folder and file is responsible for, commands, conventions, and where to make common changes.
3. [docs/FEATURES.md](docs/FEATURES.md): every user-facing feature, end to end, with the files that implement it.

## 2. Read only what the docs point to

Use the docs to find the files a task touches, and open only those. Don't re-scan the whole tree. If the
docs don't lead you to what you need, search narrowly, then fix the doc gap (see §3).

## 3. Keep the docs in step with the code

When a change affects the architecture, a module's or file's responsibility, or a user-facing feature,
update the matching doc **in the same session**:

| You changed | Update |
|---|---|
| Layers, shared state, navigation model, a dependency, or a design decision | `docs/ARCHITECTURE.md` |
| A file or folder added, moved, removed or repurposed; a command; a convention | `docs/CODEBASE.md` |
| What a user can see or do, or how a feature works end to end | `docs/FEATURES.md` |
| A missing feature gets built, or a control is drawn that doesn't work yet | `docs/BACKLOG.md`: delete the finished row, or add a new one |

Edit surgically: change only the affected sections, don't rewrite whole docs, and set `last_updated` in
the doc's front matter to the date of the change.

## 4. Plans and audits: naming convention

- Plans live in `docs/plans/plan_<N>_<feature-slug>.md`.
- Audits live in `docs/audits/audit_<N>_<feature-slug>.md`.
- The slug is the feature's name in kebab-case. The number only sets the order; it doesn't rank quality.
- Each type has its own numbering. Continue from the highest existing `N` in that folder. Never reuse a
  number and never restart the count.
- A new plan for a feature that already has one reuses that feature's slug with a fresh `N`. Set the older
  plan's `status` to `superseded` and add a `superseded_by: plan_<N>_<slug>.md` line to its front matter.
- Every plan and audit starts with YAML front matter:

  ```yaml
  ---
  title: <human-readable title>
  status: active | completed | superseded | abandoned
  last_updated: YYYY-MM-DD
  scope: <one or two sentences on what it covers>
  ---
  ```

Current files: `docs/plans/plan_1_compose-revamp.md`, `docs/plans/plan_2_local-media-player.md`, `docs/plans/plan_3_richer-local-library.md`, `docs/plans/plan_4_beyond-the-app.md`, `docs/plans/plan_5_adaptive-and-accessible.md`, `docs/plans/plan_6_crossfade-and-tag-editing.md`, `docs/plans/plan_7_backup-and-move.md` and `docs/plans/plan_8_rename-to-offstream.md`, so the next plan is `plan_9_<slug>.md`. There are no audits yet, so the first one is `audit_1_<slug>.md`.

Until plan 8 the app was called Musify, with the package `com.example.musify` in the folder `Musify/`. Plans 1 to 7 still say so, because they record what was done then.

## 5. The docs are the source of truth

Treat the docs as the source of truth. If the code and a doc disagree, don't silently follow either one:
point out the mismatch to the user, saying which doc, which file and what differs. Then either fix the
doc (if the code is right) or raise the code change (if the doc describes the intended behaviour).
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#where-the-code-differs-from-the-plan) records the
known differences between the code and plan_1.

## Quick reference

- Build: `cd Offstream && ./gradlew :app:assembleDebug`
- Install: `./gradlew :app:installDebug`
- Lint: `./gradlew :app:lintDebug` (currently 0 errors)
- Unit tests: `./gradlew :app:testDebugUnitTest` (JVM only, no emulator). Tests on a running emulator: `./gradlew :app:connectedDebugAndroidTest`, which removes the installed app's data. A change to how a screen looks needs new pictures: `tools/screens.sh record`. Rules go in plain functions with a test.
- Content must stay original: no real artists, cover art, lyrics, or another service's branding.
