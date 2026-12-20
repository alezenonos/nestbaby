# Report: local checks green on a Mac

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | PRs 59 and 60 (screenshot references recorded on Linux); branch `chore/local-ci-green` |

## Task

Alexandros, about the red rows in the local-checks table: "How to fix so that they show green as well?"
On his Mac `scripts/local-ci.sh` showed two red rows while GitHub's CI was green:

- **Screenshot tests.** The references are drawn on CI's x86 Linux runner. macOS draws text slightly
  differently (under 0.01%), so every screen with text failed locally.
- **Emulator tests.** His `~/.gradle/gradle.properties` holds the live backend settings, so the test
  build opened on sign-in instead of the sample data the tests use. Such a run could also write
  test entries to the real backend.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Screenshots on a Mac | Loosen the match threshold; keep Mac references; run in Linux | Run in an x86 Linux Docker image | A looser threshold hides real changes; Mac references fail CI. In the PR 59 fix, main's references all passed in this image | Agent |
| Without Docker | Run on the Mac and fail; skip | Skip, with the reason | A known-false red teaches people to ignore red; a skip is not a pass, and the table says so | Agent |
| Emulator settings | Ask developers to edit their properties; override in the script | Blank `-P` overrides in the script | Matches CI, where no backend settings exist; `-P` outranks `~/.gradle/gradle.properties` | Agent |
| Recording | Only checking | Also `record` mode | The same image must draw the references, or CI fails (as on PR 59) | Agent |

## What was done

- `scripts/linux-screenshots/Dockerfile`: Temurin 21 on x86 Ubuntu, plus the Android command-line
  tools, platform-tools and build-tools 36.
- `scripts/linux-screenshots.sh [check|record]`: builds the image once, copies this checkout's files
  (committed or not, without ignored ones) under `~/.cache` (Docker Desktop shares the home folder,
  not the system temp folder), and runs the screenshot task with a Gradle cache volume. `record` copies
  the new references back.
- `scripts/local-ci.sh`: on Linux it runs the screenshot tests directly; on a Mac it runs them through
  the script when Docker is running, and otherwise skips them with the reason. The emulator suite gets
  blank backend settings.
- README and CLAUDE.md: record references with `scripts/linux-screenshots.sh record` on a Mac.

## Verification / evidence

| Claim | Command or check | Expected | Actual | Evidence class | Status |
|-------|------------------|----------|--------|----------------|--------|
| Before: two rows red on the Mac | `scripts/local-ci.sh` on the PR 59 branch, before this change | Red rows for screenshots and emulator | Both red | INTEGRATED | PASS |
| The image renders as CI does | main's references in the image (PR 59 fix) | All pass | All pass | INTEGRATED | PASS |
| After: all run suites green | `scripts/local-ci.sh --no-post` from scratch on the Mac (image built, empty cache) | No red | 9 passed, 3 skipped with reasons (no Postgres twice, live services) | INTEGRATED | PASS |
| Emulator tests really ran | `build/local-ci/emulator-tests-.log` | Tests run on the managed device | "Running tests on devices: pixel6Api36", build successful | INTEGRATED | PASS |
| Without Docker the screenshot row is skipped | Docker stopped | 🟠 with the reason | Not run | STATIC | NOT_ASSESSED |
| A deleted tracked file listed last no longer ends the copy | Old and new filter in a throwaway repo with the last file deleted | New finishes | Old stopped the script (set -e); new finished | ISOLATED | PASS |
| Each run copies into its own folder, removed afterwards | `scripts/linux-screenshots.sh check` after the change | Build successful, no `work.*` folder left | As expected | INTEGRATED | PASS |
| Shell syntax | `bash -n`, `shellcheck` on the new script | Clean | Clean; `local-ci.sh` keeps three earlier shellcheck notes, not touched | STATIC | PASS |
| A test written first | | | None: this is developer tooling with no test harness. The before and after runs above stand in for one | | NOT_APPLICABLE |

## Outstanding / next steps

- The first run on an Apple-silicon Mac takes about 20 minutes (x86 emulation, empty Gradle cache);
  later runs take about 15 minutes for the screenshot suite.
- The Dockerfile pins the command-line tools download but not the base image digest.

## Change log

- 2026-12-20: created.
- 2026-12-20: review fixes: the deleted-file filter always succeeds, and each run gets its own folder (Codex review).
