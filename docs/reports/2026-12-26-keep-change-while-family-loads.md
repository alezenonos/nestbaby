# Report: Keep a change made while the family is still loading

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #187 (NB02) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's second finding: a change is dropped without a word when the phone takes more than two seconds to know its family.

## Context

Right after the app starts, or for a moment while it runs, the phone may not know the family yet. A change made then waited two seconds and was then ignored, though the screen looked as if it had been saved.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What happens after two seconds | Ignore; block the screen; keep the change and save it later | Keep it, say "Not saved yet", and save it when the family is known | The app already does this for a change the phone could not save | Agent |
| A sign-out in between | Save it for whoever signs in next; drop it | Drop it | It must never land in another family | Agent |

## What was done

- `logbook/FamilyWrites.kt` keeps such a change with the ones that could not be saved, and saves it as soon as the family is known.
- A change made before a sign-out, or before this parent was removed from the family, is dropped (`NestBabyApplication`).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C4: a change is saved once, however long the family takes (0, 1.999, 2, 2.001 and 60 seconds) | `FamilyWritesTest`; 4 cases failed with the old code put back | Saved once | Saved once | ISOLATED | PASS |
| The parent is told once when it takes too long | Same | Told once | Told once | ISOLATED | PASS |
| C1: a change still waiting at sign-out is never saved | Same | Not saved | Not saved | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A change that waits is kept while the app is open, not on disk. If the phone closes the app before the family is known, it is gone.
- The "Not saved yet" message suggests the phone's storage may be full, which is not the cause here.

## Change log

- 2026-12-26: created.
