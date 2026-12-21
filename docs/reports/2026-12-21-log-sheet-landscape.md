# Report: The + sheet scrolls when the screen is too short (landscape)

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #72, branch `fix/log-sheet-landscape` |

## Task

From the second emulator QA run: "Can we raise issues for the fails or anything found in qa?" and "Can we plan to address each following best practices?" Alexandros agreed to start with #72. Goal: every choice in the "What happened?" sheet can be reached on a phone held sideways.

## Context

The sheet opens fully (`skipPartiallyExpanded = true`, from #52). In landscape the screen is
about 390 dp tall, shorter than the sheet's content (title, timer button, three rows of tiles),
and the content did not scroll. Only the first row of tiles could be reached, so Nappy,
Medicine, Temperature, Vaccine and Memory could not be opened.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to make every choice reachable | (a) scroll the content; (b) more tiles per row when the screen is wide; (c) both | (a) | Android's adaptive-layout guidance is that content taller than the window scrolls; one modifier fixes every short screen (landscape, split screen, large font), not only wide ones. (b) is a layout change worth doing only if a designer wants it. | Agent (plan agreed by Alexandros) |
| How to test it | emulator rotation test; Compose test in a height-limited box | Compose test in a 300 dp box | Reproduces the bug deterministically without depending on device rotation; same root cause. | Agent |

## What was done

- `ui/LogSheet.kt`: the sheet's column gets `verticalScroll(rememberScrollState())`.
- `androidTest/.../ui/LogSheetTest.kt`: new regression test. It shows the sheet in a 300 dp tall box, scrolls to Vaccine and Memory, and taps each one.
- `screenshotTest/.../DraftScreenshotTest.kt`: new `LogSheetLandscapeScreenshot` (844 × 390 dp). The reference was recorded in the Linux container.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The test reproduces the bug | `:app:pixel6Api36DebugAndroidTest` with the class filter, before the fix | fails: nothing to scroll | "Semantic Node has no parent layout with a Scroll SemanticsAction" | INTEGRATED | PASS |
| Every choice is reachable on a short screen | same, after the fix | Vaccine and Memory scroll into view and pick their form | 1 test, 0 failures | INTEGRATED | PASS |
| Landscape layout reference | `scripts/linux-screenshots.sh record` | the sheet's top at 844 × 390 | recorded; the portrait reference is unchanged | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| On a real phone in landscape | manual check on the emulator | all choices reachable | not yet run | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- After merge, re-check on the emulator in landscape (part of the next QA run).
- More tiles per row on wide screens stays optional; ask the owner if wanted.
