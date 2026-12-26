# Report: Keep the other parent's correction when saving an edit

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #185 (NB01, the part on one phone) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's first finding: one parent's edit puts back what the other parent had just corrected.

## Context

Everything about an entry except its kind and time is one block of details. A parent opens a medicine to change its name. While the form is open, the other parent's corrected dose arrives. Saving wrote the whole block as the form had it, so the old dose came back and nobody was told.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What an edit saves | The whole block; only the fields this parent changed | Only the changed fields | It is the smallest change that keeps both corrections, and needs no change to the live database | Agent |
| Fields that say one thing together | Each on its own; as a group | Dose and unit, milk and brand, and what a nappy held go as a group | "5" from one parent and "ml" from the other could be a dose nobody typed | Agent |
| Both parents change the same field | Ask; keep the later | Keep the later, as before | Accepted by the owner on 2026-12-19 | Human |
| One parent removes the weight of a growth entry and the other its length | Save an empty entry; keep the later parent's form | Keep the later parent's form | An entry with no measurement cannot be shown, so it would vanish from the log. Found by the automated review of the pull request | Agent |

## What was done

- `logbook/MergedDetails.kt` works out the details to save from the entry as it is stored, as the form opened and as it was saved.
- `DatabaseEntryStore` and `PowerSyncEntryTable` read and write the entry in one step, so nothing can arrive in between.
- The entry as the form opened is kept when the phone is rotated (`ui/NestBabyApp.kt`), as the form is.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C4: a name edit keeps the dose the other parent corrected meanwhile | Unit tests in `DatabaseEntryStoreTest`; 3 failed with the old way of saving put back | New name and corrected dose | New name and corrected dose | ISOLATED | PASS |
| Fields that belong together are never mixed; what an import kept stays | `MergedDetailsTest` | As in Decisions | As in Decisions | ISOLATED | PASS |
| C4: two removals never leave an entry with nothing in it | `MergedDetailsTest`; failed before the check was added | The later parent's measurement stays | The later parent's measurement stays | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Between two phones the same loss is still possible at upload: issue 186, the next pull request.
- When both parents change the same field, the later one stays and nobody is told (accepted on 2026-12-19).
- If one parent changes the food of a meal while the other notes a reaction to it, the reaction stays under the first food's name until the meal is edited; dropping it could hide a reaction.

## Change log

- 2026-12-26: created.
