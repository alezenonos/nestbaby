# Report: Short labels stay whole at the largest font size

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #73, branch `fix/large-font-labels` |

## Task

From the second emulator QA run (https://claude.ai/artifact/94NRRKAfPX21hd6YH3rSyT). Alexandros asked to raise issues for what QA found and to fix each one following best practice, one PR each.

## Context

At 200% font size (Android 14+), QA saw tab labels cut off ("Today"), tile labels broken mid-word ("Breastfeed", "Temperature") and Today's card titles wrapping. 130% was fine.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to keep labels whole | let them wrap; ellipsis; shrink to fit on one line; fewer tiles per row at large scale | shrink to fit (`TextAutoSize.StepBased`, one line) for short labels only | A one-word label that wraps mid-word or ends in "…" is unreadable; shrinking only when needed keeps the user's size wherever it fits. Body text is left to wrap as the user chose. | Agent |
| Smallest size | 6 to 10 sp | 6 sp floor | It is a floor, not a target: at 200% the labels land well above it (see the screenshots) | Agent |

## What was done

- `ui/Labels.kt`: `fitOnOneLine(size)`, shrink-to-fit with the label's usual size as the maximum.
- Used for the tab bar labels, Today's card titles and the + sheet's tile labels.
- `LargeFontTest` (androidTest): at font scale 2 every one of these labels is on one line and not cut off.
- Two screenshot previews at font scale 2 (Today, the + sheet).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The test reproduces the bug | `LargeFontTest` before the fix | fails | "Breastfeed" breaks over 2 lines; "Today" is cut off | INTEGRATED | PASS |
| Labels whole at 200% | same, after the fix | 2 tests pass | 2 tests, 0 failures | INTEGRATED | PASS |
| Normal size unchanged | `scripts/linux-screenshots.sh record` | no existing reference changes | none changed; two new references | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| Other screens at 200% (forms, Family) | manual QA | | not checked | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Longer text (Today's card details, e.g. "Paracetamol") still wraps, and can break a long word at 200%; that is body text and is left as the user's choice of size. Worth a look in the next QA run.
