# Report: bring photos back straight from a saved copy

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for the owner's review |
| Related | Branch `claude/project-thread-o14nyy` |

## Task

The owner asked what a parent gets back after losing a phone. The records return by themselves, but most photos only
come from a saved copy, and that meant unzipping the file on the phone and finding the folder inside it. He chose
"Easy restore first, then reminder": the app opens a saved copy itself. The reminder is a change of its own.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Order | Reminder first; restore first | Restore first | A reminder to save copies is worth little if they are hard to use | Owner |
| Reading the file | Stream it twice; copy it to the phone first | Copy to the app's cache, take out one photo at a time | A zip is read from its end and the file may be in the cloud. Costs free space for one more copy | Agent |
| Unencrypted photos | Leave them to Android to clear; delete them | Deleted when done, on leaving, and at the next start | The app keeps photos encrypted everywhere else | Agent |
| Choosing the file | Ask again for the photos; use the file just read | The same file is offered once nothing is left to save | The parent looks for the file once | Agent |
| The photo folder | Remove it; keep it | Kept as the second choice | Photos from another app come as a folder | Agent |

## What was done

- `photos/ZippedPhotos.kt`: a zip file as a place to take photos from. `SavedPhotosFlow` asks for each photo just
  before it adds it.
- `ui/importing/`: "Choose the saved copy" next to "Choose the photo folder", and "Bring the photos back" after a
  copy's records are in, or at once when they were all here already, as on a new phone.
- A reminder tap that closes the screen, or being removed from the family, also deletes the opened copy. A review of
  the change found both, and that the offer could repeat for photos the copy does not have.
- The read-me inside a saved copy, the README and the design no longer tell a parent to unzip.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Photos are taken out one at a time, only after the parent agrees; one damaged photo does not stop the rest | `ZippedPhotosTest`, `SavedPhotosFlowTest`, seen failing first | As in the design | As expected | ISOLATED | PASS |
| Nothing unencrypted is left after finishing, leaving halfway, or a file that is no copy | `ZippedPhotosTest` | No file left | As expected | ISOLATED | PASS |
| A name inside the file cannot choose where it is written | `ZippedPhotosTest` | Written only in the copy's place | As expected | ISOLATED | PASS |
| The new screens | Screenshot tests, looked at | Buttons and texts as decided | As expected | ISOLATED | PASS |
| Android draws a photo taken from the zip | `ZippedPhotosPhoneTest` on an emulator | A red picture of 300 by 200 | See the pull request | INTEGRATED | See the pull request |
| Leftovers are deleted at the next start | Read in the code only | | | STATIC | PARTIAL |
| A copy in Google Drive, on a real phone | Not tried | Photos back without unzipping | | | NOT_ASSESSED |

## Outstanding / next steps

- Try once on a real phone: save a copy to Drive, remove the app, sign in again, bring the photos back.
- The phone needs free space for the whole copy while photos are brought back. When there is too little, the message
  says to check it.
- The reminder to save a copy follows in its own pull request.

## Change log

- 2026-12-26: created.
