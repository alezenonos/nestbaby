# Report: keep the tab titles clear of the status bar

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-ra5ny4` |

## Task

"The app extends too high close to the time, right?" On a phone, the title of Today and Timeline started right under the
clock, with almost no gap.

## Context

The app draws edge to edge, so each screen must leave room for the status bar itself. The four tabs share one header,
which left a fixed 36 dp. That is only enough where the status bar is short: around a camera cutout it is taller. Every
other full screen already asks the phone for the real height (`FullScreen`), so only the tabs were affected.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to leave room | a larger fixed gap; the phone's own height | the phone's own height | A fixed gap is wrong on some phone, whatever its size | Agent |
| Gap below the status bar | any | 12 dp | What 36 dp gave under a standard 24 dp status bar, the look the design had | Agent |

## What was done

- `ui/NestBabyApp.kt`: the tabs' header starts 12 dp below the phone's status bar (and camera cutout) instead of 36 dp
  below the top of the screen.
- `androidTest/.../ui/StatusBarTest.kt`: each tab's title under a 60 dp status bar.
- The reference screenshots of the tabs were drawn again: they have no status bar, so the header sits 24 dp higher.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The emulator tests fail with only the new test added | hand-started CI run 51796395933, commit `8c86ec5` | the emulator job fails | it failed; its log does not name the tests | INTEGRATED | PARTIAL |
| All four titles start at least 8 dp below a 60 dp status bar | `StatusBarTest` in the hand-started CI run on the fix | clear of the bar | see the pull request | INTEGRATED | NOT_ASSESSED |
| Without a status bar the tabs look the same, 24 dp higher | screenshot tests; only the tabs' references changed | no other screen changes | as expected | ISOLATED | PASS |
| The gap on the phone where it was seen | by hand, on the next test build | a clear gap | not run | DEPLOYED | NOT_ASSESSED |

The results of every other suite are in the local checks table on the pull request.

## Outstanding / next steps

- Look at the four tabs on the phone in the next test build.

## Change log

- 2026-12-25: created.
