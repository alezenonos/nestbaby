# Report: three small fixes from the QA pass of 25 December

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issues #151 and #106, branch `claude/project-thread-059ag4` |

## Task

Fix the three small findings of issue 151: a new guest code says "ends in 2 days", the memory form crops a tall photo
and says "Photo" over two, and Back on the Growth form drops typed values without asking. Added the same day, when
he asked for the open issues to be fixed before he installs a new version: what is left of issue 106 and is small, the
date picker's US-style dates.

## Context

The QA pass ran on an earlier build (76f0131), so each finding was first looked for in the code of main at 34e93a4.
All three were still there.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the time left reads | round days up; hours | hours, to the nearest one | The screen that makes the code says 72 hours, so the two now agree. Days rounded up would promise up to a day too much | Agent, from the issue's suggestions |
| Which photos on the form are whole | all; the main one | the main one | As on the memory's page: the others are small previews in a row | Agent |
| Whether a form asks before it is left | close the finding; Growth; every form | Growth | It is the form the finding names. The asking is one shared function (`askBeforeLeaving`), so another form needs one line | Agent |
| Dates in the picker on a US-English phone | leave (the choice of 23 December); day first | day first in English | He now wants the leftovers fixed. Other languages keep their own order, which is already day first in Greek | Agent |
| When it asks | always; only after a change | only after a change | A form opened by mistake closes in one tap | Agent |

## What was done

- `family/InviteStatus.kt`: `inviteLine` gives hours, to the nearest one, and "under an hour" at the end.
- `ui/PhotoViews.kt`, `ui/PhotoHosts.kt`: the form's main photo, saved or just picked, is drawn whole, and the
  heading is "Photos" from two up.
- `ui/LeavingForm.kt`, `ui/GrowthScreens.kt`: the back arrow and the phone's Back ask "Leave without saving?" once a
  measure or the time was changed, also when editing.
- `ui/WhenRow.kt`: the date picker is given British dates on any English phone, for its headline, its week and what is
  typed. What was picked still survives turning the phone (`pickerSaver`).
- README: where the main photo shows whole.
- `.github/workflows/ci.yml`: the main job may take 45 minutes, as in the release workflow. With today's changes the
  mutation tests no longer fit in 30, so GitHub stopped the run on main and on this branch before they finished.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A code just made says 72 hours, and never less than it has by more than half an hour | `InviteStatusTest`, seen failing first | "ends in 72 hours" | as expected | ISOLATED | PASS |
| A tall picked photo shows whole on the form, and two photos are "Photos" | `PhotoFieldsTallPickedScreenshot`, `MemoryFormPhotosScreenshot`, looked at | both dots in view; "PHOTOS" | as expected | ISOLATED | PASS |
| On a US phone the picker writes the day first and starts the week on Monday | `DateDialogOnUsPhoneScreenshot`, looked at before (`Dec 3, 2025`) and after | "3 Dec 2025" | as expected | ISOLATED | PASS |
| Typing a date in the picker, and turning the phone while it is open | by hand | day first; kept | not run | DEPLOYED | NOT_ASSESSED |
| Back on Growth asks after a change, keeps what was typed, and leaves at once when nothing changed | `GrowthFormTest` (emulator, GitHub only; not seen failing first, as there is no emulator here) | asks; keeps; leaves | as expected (run 51843092484) | INTEGRATED | PASS |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |
| Real photos on the form of a phone | by hand | whole | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Issue 106: a memory restored from a saved copy does not name who wrote it. The memory table has no place for it, so
  it needs a database change.
- The other forms, the memory form among them, still close without asking when Back is pressed.
- A look at the three on a phone, in the next test build.

## References

- <https://github.com/alezenonos/nestbaby/issues/151>
- `docs/reports/2026-12-25-whole-memory-photos.md`

## Change log

- 2026-12-25: created.
