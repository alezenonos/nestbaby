# Report: Save a copy of the family's log

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Step 6b of `docs/superpowers/specs/2026-12-18-app-blueprint.md`; design `docs/superpowers/specs/2026-12-22-save-a-copy-design.md`; builds on PRs #87, #94 and #95 |

## Task

Alexandros: "can we progress the app in terms of anything pending before publishing a first version?"
Goal of this change: a parent saves the family's log as one file they keep, and can put it back.

## Context

What it does was agreed on 2026-12-19: one zip, handed to the phone's own save screen, read back by the
import. The blueprint left the columns and the way back to this design. Growth entries came after it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the file goes | the phone's save screen; a cloud account in the app | the save screen | No account or permission needed | Human partner, 2026-12-19 |
| What is read back | the readable columns; the exact record next to them | the exact record | Nothing is lost to rounding or wording | Agent |
| Ids of records that come back | the old id; a new one derived from it | derived, unless the family still has the old one | The server never takes back a deleted record's id | Agent |
| Who the records say they are from | the names in the file; "Another app", as any import | "Another app" | Names in the file must not reach guests | Agent |
| A guest types a formula into the log | leave it; guard it | an apostrophe before it | A parent opens the file in a spreadsheet | Agent |
| Saving fails halfway | leave the file; delete it | delete it if new, never an older file | A broken file must not pass for a backup | Agent, from the code review |

## What was done

- `exporting/`: the zip and its tables, and the flow from the tap to the saved file.
- `importing/`: the import reads either kind of file (`ImportFile`); `SavedCopy` reads this app's own.
- Family tab: "Save a copy" for parents, with its screen. The import's texts mention saved copies.
- README, blueprint, assessment plan (C5) and privacy policy ("Your rights") updated.
- No database change, no new permission, no new dependency.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The first tests were seen to fail before the code | build tools were still downloading | fail | tests were written first, but not run until the code was there | | NOT_ASSESSED |
| The tests for the review's findings failed first | `:app:compileDebugUnitTestKotlin` | does not compile | did not compile | ISOLATED | PASS |
| The columns read as the agreed sample does | `FamilyCopyTest` | the sample of 2026-12-19 and the app's own words | 0 failures | ISOLATED | PASS |
| Every kind of entry and a memory survive the round trip unchanged | `SavedCopyTest` | the record that was saved | 0 failures | ISOLATED | PASS |
| C5: a copy goes into the signed-in parent's family only | `SavedCopyTest`, labelled C5 | the parent's family, baby and user id | 0 failures | ISOLATED | PASS |
| A copy brings back only what is gone, and twice adds nothing | `ImportFlowTest` | the design | 0 failures | ISOLATED | PASS |
| A failed save leaves no broken new file and never deletes an older one | `CopyFlowTest` with a stand-in for the picked file | the design | 0 failures | ISOLATED | PASS |
| The screens look right | screenshots, looked at | the design | as expected | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the pull request comment | ISOLATED | see PR |
| Saving through the phone's real save screen, to the phone and to a cloud drive | on a phone | the file opens in a spreadsheet and comes back | not run | DEPLOYED | NOT_ASSESSED |
| Records brought back reach the other phone | they are saved by the same step as any import, which the two-phone test covers | arrive | not run with a copy | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Try it once on a real phone before the first release: save to a cloud drive, open it, bring it back.
- Photos get their own folder in the file when they exist (step 7).
- The design lists the known limits.

## Change log

- 2026-12-22: created.
