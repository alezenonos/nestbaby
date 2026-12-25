# Report: match photo files that got a copy number

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-qp9y1m`; report 2026-12-23 saved photos |

## Task

One saved photo was not added: the phone had put " 1" in its file name when it was saved, so the name no longer matched
the one its memory uses. The app should recognise such names by itself.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which names count as a copy | any ending; a short number | one or two digits before the ending, as " 1", " (1)" or "(1)" | These are the shapes phones add. A year, or a digit that is part of the name, is not a copy number | Agent |
| Both the photo and a copy are there | either; the exact name | the exact name | It is surely the right one | Agent |
| A file that another memory names exactly | may stand in; never | never | It is that memory's own photo | Agent |
| Name kept on the photo | the file's; the memory's | the memory's | Choosing the folder again then adds nothing twice | Agent |

## What was done

- `photos/SavedPhotos.kt`: a file is also found by its name without the copy number, for imported photos and for the
  photos of a saved copy, whose id ends the file name.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The three shapes are found, kept under the memory's name, and not added twice | `SavedPhotosFlowTest`, failing before the change | the photo goes to its memory once | as expected | ISOLATED | PASS |
| A lost photo comes back from a copy of a saved copy's file | same, failing before the change | the photo returns | as expected | ISOLATED | PASS |
| The exact name wins; another memory's file and names that only look alike are not taken | same | not taken | as expected | ISOLATED | PASS |
| A renamed file on a phone | by hand | found | not run | DEPLOYED | NOT_ASSESSED |

The results of every suite are in the local checks table on the pull request. The emulator and two-phone tests cannot
run in a cloud container.

## Outstanding / next steps

- Phones that mark copies in another way ("copy of", "_1") are not recognised.

## Change log

- 2026-12-25: created.
