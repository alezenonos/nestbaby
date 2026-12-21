# Report: An empty Timeline says what to do

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #74, branch `fix/empty-timeline` |

## Task

From the second emulator QA run (https://claude.ai/artifact/94NRRKAfPX21hd6YH3rSyT). Alexandros asked to raise issues for what QA found and to fix each one following best practice, one PR each.

## Context

With nothing logged, or a filter with no entries, the Timeline showed only its filter chips over a blank page.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to show | blank; a message; a message plus a button | a message naming what is missing and pointing to + | Material's empty-state guidance: say why it is empty and how to fill it; the + button is already on screen, so no second button | Agent |
| Where the text lives | in the composable; a small function | `emptyTimelineText(filter)` in `logbook/` | Unit-testable, per filter | Agent |

## What was done

- `logbook/EmptyTimeline.kt`: the text for all entries and for each filter.
- `ui/TimelineScreen.kt`: shows it when the filtered days list is empty.
- `EmptyTimelineTest` (unit) and a `TimelineEmptyScreenshot` preview.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Test fails first | `testDebugUnitTest --tests '*EmptyTimelineTest*'` before the code | fails | "Unresolved reference 'emptyTimelineText'" | ISOLATED | PASS |
| Each filter's message | same, after | passes | passes | ISOLATED | PASS |
| Empty screen layout | Linux screenshot record | message under the chips | recorded | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
