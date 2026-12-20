# Report: Issue 48, sample memories shown to a real family

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | Issue #48; PR #61 (memories), which fixed the behaviour; branch `claude/project-thread-093ayi` |

## Task

The human partner: "Issue 48 needs fixing". The emulator QA run of 2026-12-20 found the Memories tab
showing the draft's sample memories to a signed-in family (app code of `main` at 97dc258), and asked
that the fix come with a scripted test that reproduces it.

## Context

At 97dc258, `NestBabyApp` passed `sampleMemories` to the Memories tab and Today whatever the
signed-in state. PR #61 (merged 2026-12-20) gave `Logging` a `memories` store: the signed-in app
passes the synced `DatabaseMemoryStore`, and only a build without backend settings falls back to the
sample memories. The issue stayed open because PR #61 did not name it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What this change adds | Change the screens again; add only a regression test | Only regression tests: the behaviour on `main` is already right | Surgical: nothing left to fix in the code; the issue asked for a scripted test | Agent |
| An empty-state message | Add one; keep the tab's intro and "+ Memory" | Keep as is | The issue suggested one only if PR #61 was delayed; the intro and button already say what to do | Agent |

## What was done

Two screenshot tests in `DraftScreenshotTest.kt` over a family's own (empty) memory store:
`MemoriesOfAFamilyWithNoneScreenshot` (no memory cards) and `TodayOfAFamilyWithNoMemoriesScreenshot`
(Memories card: 0, "None today"), with their reference images.

## Verification / evidence

| Claim | Command or check | Expected (from the issue) | Actual | Evidence class | Status |
|-------|------------------|---------------------------|--------|----------------|--------|
| A family with no memories sees none on the Memories tab | `MemoriesOfAFamilyWithNoneScreenshot` | No sample memories | No memory cards; intro and "+ Memory" only | ISOLATED | PASS |
| Today counts the family's own memories | `TodayOfAFamilyWithNoMemoriesScreenshot` | 0 | 0, "None today" | ISOLATED | PASS |
| The signed-in app passes the synced memory store | Read `NestBabyApplication.kt` (`memories = DatabaseMemoryStore(...)`) | Database store, not samples | As expected | STATIC | PASS |
| The tests would have failed at 97dc258 | Not run: that commit has no `Logging.memories`, so the tests do not compile there | | | | NOT_ASSESSED |
| On a real signed-in phone | Not re-run on the emulator QA setup | | | | NOT_ASSESSED |

## Outstanding / next steps

- A rerun of the emulator QA pass on a signed-in family would confirm it end to end.

## References

- Issue #48; PR #61; QA run linked from the issue.

## Change log

- 2026-12-20: created.
