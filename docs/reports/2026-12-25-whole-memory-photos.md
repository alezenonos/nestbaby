# Report: whole photos on memories, and no "another app" label

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-42kr9k` |

## Task

From trying the first test build: "the photos are cropped, a lot of empty space and no need to say imported". This
change is the two small fixes he chose to have before the first release: show the whole photo, and say nothing about
an import on memories. A new look for memories comes after that release.

## Context

A memory's main photo was cut to 4:3 on its page and to 16:9 on its card, so a tall photo lost its top and bottom,
often the faces. An imported memory said "Another app" on its card and "Brought in from another app" on its page.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When | with the new look; before the first release | before the first release | It changes only what is shown, and the release needs a new test build anyway | Human |
| Where the photo is whole | the page; the page and the card | both | The card cut even more off than the page | Human (the fix as put to him: whole photos) |
| Second and third photo, and the photos on the form | whole; small and cut as today | as today | They are small previews; a tap on the page opens one whole | Agent |
| Which records lose the label | memories; every record | memories | The complaint was about memories. On feeds, nappies and health it still stands where the name of who logged it would | Agent |
| The list while pictures load | let it move; remember shapes | remember each photo's shape until the app closes | Otherwise the list jumps when a parent scrolls back up | Agent |

## What was done

- `logbook/Memory.kt`: `writer` names who wrote a memory, or nobody when it was brought in; the card and
  `authorLines` use it.
- `ui/PhotoHosts.kt`: `WholePicture` shows a picture in its own shape; `WholePhoto` loads one from the store.
- `ui/PhotoViews.kt`, `ui/MemoriesScreen.kt`: the main photo on the page and the card is drawn whole.
- README: both behaviours.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A memory brought in names no source and no writer; one written here still names its writer | `BroughtInTest`, seen failing first | nothing; "Written by Sam" | as expected | ISOLATED | PASS |
| A tall and a wide picture show whole | `WholePicturesScreenshot`, looked at before the fix (both dots of the tall one cut off) and after | both dots of each in view | as expected | ISOLATED | PASS |
| The card and the page give the main photo its own shape | `MemoriesWithPhotosScreenshot`, `MemoryWithPhotosScreenshot`, looked at | a tall photo stays tall | as expected | ISOLATED | PASS |
| At least 90% of mutations make a test fail | `:app:pitestDebug`, before one parameter was renamed in a screen file | 90% or more | passed | ISOLATED | PASS |
| The list does not jump when scrolling back up | by hand on a phone | no jump | not run | DEPLOYED | NOT_ASSESSED |
| Real photos show whole on a phone | by hand on a phone | whole | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- The two checks on a phone, in the next test build.
- The new look for memories, after the first release.

## References

- `docs/reports/2026-12-23-saved-photos.md`: how photos reach imported memories.

## Change log

- 2026-12-25: created.
