# Report: remove the design note from the Nappy form

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #49; branch `fix/nappy-design-note` |

## Task

Alexandros: "The failed tests should be issues on the repo with suggested next steps", then "Yes"
to fixing them one pull request each. This is the first: issue #49, found in the emulator QA run of
2026-12-20.

## Context

The Nappy form ended with "The common case is three taps: open, pick Wet, save." in grey under the
note field (`ui/Forms.kt`). It is a design note from the clickable draft, not text for parents.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to do with the line | Reword it as a hint; remove it | Remove it | The form is self-explanatory, and the logging design has no hint text on the other forms | Agent, from the issue the owner asked for |
| Which screenshot references to re-record | All that differ locally; only the Nappy one | Only `NappyScreenshot` | Three other references (Today, Today still feeding, Welcome) differ by under 0.01% on this Mac with no code change; they pass in CI, so re-recording them would be noise | Agent |

## What was done

- `ui/Forms.kt`: removed the line.
- `NappyScreenshot` reference re-recorded.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The old reference catches the change | `./gradlew :app:testDebugScreenshotTestDefaultTestSuite` before re-recording | `NappyScreenshot` fails | Failed, 0.32% difference | ISOLATED | PASS |
| The form no longer shows the note | New `NappyScreenshot` reference, inspected | Chips, rash switch, when, note field, Save; no grey line | As expected | ISOLATED | PASS |
| Local suites | `scripts/local-ci.sh` | All green | ktlint, detekt, Lint, unit tests, Kover, PIT (90%), debug build green. Screenshot tests: 3 failures, the Mac-only noise below, none in this change. Emulator tests: 4 failures, all because the app opened on the sign-in screens: the local build picks up the backend settings in `~/.gradle/gradle.properties`, which CI does not have. With those settings blanked (`-Pnestbaby.supabaseUrl=` and the other two) the same tests pass, checked on the #52 branch | ISOLATED | PARTIAL |
| CI on the branch | GitHub Actions | Green | Pending at time of writing | INTEGRATED | NOT_ASSESSED |
| On a device | Emulator | Line gone | Not run for this change | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Running `scripts/local-ci.sh` on a Mac whose `~/.gradle/gradle.properties` holds the backend
  settings makes every emulator test fail, because the app opens on sign-in. The script could blank
  those three properties for the emulator suite. Not changed here.
- Three screenshot references differ slightly when rendered on this Mac (under 0.01%). Not
  touched here; worth a separate look if local runs should be fully green.

## References

- Issue #49; QA one-pager of 2026-12-20.

## Change log

- 2026-12-20: created.
