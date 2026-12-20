# Report: open the "What happened?" sheet fully

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code, on the owner's Mac) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | Issue #52; branch `fix/log-sheet-fully-open` |

## Task

Second of the one-PR-each fixes Alexandros approved after the emulator QA run of 2026-12-20: issue #52.

## Context

Tapping + opened the "What happened?" sheet at half height. On the QA emulator (1080x2400, density
420, font scale 1.0) the last row of choices, Vaccine and Memory, sat below the screen edge, so
logging a vaccine needed a drag first.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to show every choice | Open the sheet fully; make the content scroll; shrink the buttons | Open fully (`skipPartiallyExpanded = true`) | One line; the sheet's content is shorter than the screen, so fully open shows all of it; a half state adds nothing for a sheet this size | Agent, within the issue the owner asked for |
| Regression test | Emulator test on the managed device; on-device check on the QA emulator | On-device check, and the test left out | See "What was tried" | Agent; flagged for the owner |

## What was done

- `ui/NestBabyApp.kt`: the sheet's state skips the half-open stop.

## What was tried

An emulator test (`MainActivityTest`) that opens the sheet and checks that the Vaccine button is
whole on screen. On the managed Pixel 6 device (the one CI uses) it passed with and without the fix,
at font scale 1.0 and at 1.5, so it could not reproduce the bug there; a test that passes either way
guards nothing, so it is not in this change. Why the managed device fits the half sheet when the QA
emulator does not is not known.

## Verification / evidence

| Claim | Command or check | Expected (from the issue) | Actual | Evidence class | Status |
|-------|------------------|---------------------------|--------|----------------|--------|
| The bug shows on the current build | QA emulator, main build, tap + | Vaccine below the edge | "What happened?" at y=1361, Temperature the last row on screen, no Vaccine | INTEGRATED | PASS |
| The fix shows every choice | QA emulator, this branch installed over the app (`adb install -r`, sign-in and data kept), tap + | Vaccine and Memory whole on screen | Sheet opens fully; Vaccine row at y=2182, above the bottom edge | INTEGRATED | PASS |
| Automated regression test | Managed device | Fails before the fix | Passed before and after: not reproducible there | INTEGRATED | NOT_ASSESSED |
| Existing emulator tests | `:app:pixel6Api36DebugAndroidTest`, backend settings blanked | Pass | 4 of 4 pass | INTEGRATED | PASS |
| Style, Lint | ktlint, detekt, Lint | Pass | Pass | STATIC | PASS |
| CI on the branch | GitHub Actions, emulator workflow started by hand | Green | Pending at time of writing | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- No automated test catches this bug. If the owner wants one, a screenshot test can't show sheet
  state; the next thing to try is an emulator test on a device profile that matches the QA emulator.
- The QA emulator now runs this branch's build (main plus this one line). Installing main again
  puts it back.

## References

- Issue #52; QA one-pager of 2026-12-20.

## Change log

- 2026-12-20: created.
