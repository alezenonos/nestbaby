# Report: say where photos go on the import screen

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-qp9y1m`; report 2026-12-25 photo copy names |

## Task

A parent who picked one photo under "Choose the file" was told only that it isn't an export file. And the screen said how
many photos were missing, but not from which memories. The human partner approved changing both.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How a picture is recognised | its first bytes; the type the phone gives it | the type | It covers every picture format in one line | Agent |
| When no photo is missing, or no family exists yet | the same pointer; another text | "The app asks for photos once your history is in" | The photo folder button is not on the screen then | Agent |
| A long list | all; the first few | five, then "Show all" | Before the first folder every photo is missing | Agent |
| A memory missing two photos | once; twice | twice | The list then matches the count above it, as on the folder's own screen | Agent |

## What was done

- `importing/`: a picture chosen as the file gets its own message, which points to the photo folder button when that
  button is there.
- `photos/SavedPhotos.kt`: gives the titles of the memories missing a photo instead of their number.
- `ui/importing/`: the import screen lists them.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A picture gets its own message, here and when starting a family from a file | `ImportFlowTest`, `SetupImportTest`, failing before the change | the photo message | as expected | ISOLATED | PASS |
| The message points to the button only while photos are missing | `ImportTextTest`, failing before the change | pointer only then | as expected | ISOLATED | PASS |
| Export files are still read, whatever type the phone gives | `ImportFlowTest` | read | as expected | ISOLATED | PASS |
| The missing photos are named by memory | `SavedPhotosFlowTest` | the titles | as expected | ISOLATED | PASS |
| Both screens look right | two screenshot tests, looked at | readable, button below the message | as expected | ISOLATED | PASS |
| "Show all" opens the whole list | by hand | all titles | not run | DEPLOYED | NOT_ASSESSED |
| Picking a photo on a phone | by hand | the pointer | not run | DEPLOYED | NOT_ASSESSED |

The results of every suite are in the local checks table on the pull request. The emulator and two-phone tests cannot
run in a cloud container.

## Outstanding / next steps

- A file app that gives a picture no type still leads to the old message.

## Change log

- 2026-12-25: created.
