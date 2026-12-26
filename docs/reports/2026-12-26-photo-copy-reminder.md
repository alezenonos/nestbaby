# Report: remind parents to save a copy of new photos

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for the owner's review |
| Related | Design `2026-12-22-save-a-copy-design.md`, "The reminder"; follows `2026-12-26-photos-from-saved-copy.md` |

## Task

The owner asked whether saving a copy should be recommended every night, because photos are not kept on the server. He
approved sketches of a calmer reminder: only when there are new photos in no copy, and once a week at most.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When to remind | Every night; when photos are in no copy | When photos are in no copy, weekly at most | Nothing to do means nothing to say | Owner, from the sketches |
| Where | Notification; Today; Memories | A card above the memories, and the Family tab's row | It is about photos, and is not urgent | Owner, from the sketches |
| Whose photos | All on the phone; those this parent added | Those this parent added, and those of a parent who left | Two parents are not both asked about one photo | Agent |
| Which copies count | Every copy; the last | The last | The parent is told that older ones can be deleted | Agent |
| A copy on the phone itself | Counts; does not | Does not count, and the screen says why | It is lost with the phone | Owner, from the sketches |
| Where it is remembered | Database; this phone | This phone | A file one parent put somewhere is not the family's data, and the server learns nothing new | Agent |

## What was done

- `exporting/CopyRecord.kt`: the photos in the last copy and the quiet week. `CopyFlow` tells it of each copy, and says
  how large one would be.
- `exporting/CopyText.kt`: the place a copy went to, sizes and the reminder's words.
- `ui/exporting/`: the card, the Family row, and the Save a copy screen before and after saving.
- A review of the change found eight faults, all fixed. The main ones: photos of an undone import were asked for
  for ever; a copy made right after the app started could be without photos and still say it had everything; a copy
  damaged by a failed save still counted; the parent was told to delete older copies before the new one was seen in
  Drive; the card could appear out of sight above the album.
- The automated review of the pull request found two more, both fixed: a parent who had brought back only the records
  of a copy was told to delete that copy; a full photo that arrived after its small one was counted late.
- `Photo.mine`: whether the other parent added it.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The count, the quiet week, and that they survive a restart and end at sign-out | `CopyRecordTest`, written first | As in the design | As expected | ISOLATED | PASS |
| Only photos the copy really holds count; a copy on the phone or a failed one counts for none | `CopyFlowTest`, written first | As in the design | As expected | ISOLATED | PASS |
| The other parent's photos are not counted; those of one who left, and only of memories on show, are | `CopyFlowTest`, `FamilyPhotosTest`, `FamilyViewTest` | As in the design | As expected | ISOLATED | PASS |
| The parent is not told to delete older copies while a memory names a photo that is not in the app | `CopyFlowTest`, failed before the fix; the screen's wording read in the code | As in the design | As expected | ISOLATED (state), STATIC (wording) | PASS |
| A full photo that arrives later is counted at once | `CopyFlowTest`, `FamilyPhotosTest`, failed before the fix | Counted when the file is here | As expected | ISOLATED | PASS |
| The card's count and buttons, and that it stays away in the quiet week; a guest gets no nappy photos or printing | `ShownTest`, added after the code | As in the designs | As expected | ISOLATED | PASS |
| Words, sizes and places | `CopySizeTest` | As sketched | As expected | ISOLATED | PASS |
| The screens | Screenshot tests, looked at | As sketched | As expected | ISOLATED | PASS |
| It is forgotten when the photos leave this phone, and not when the server ends a session | `PhotosOwnerTest` | As in the design | As expected | ISOLATED | PASS |
| The card scrolls into view when it appears at the top of the album | Read in the code only | | | STATIC | PARTIAL |
| The addresses of Google Drive and the phone's own folders on a real phone | Not tried | "in Google Drive"; "only on this phone" | | | NOT_ASSESSED |

## Outstanding / next steps

- Try once on a real phone: save a copy to Google Drive and one to Downloads, and compare the two screens.
- An automatic weekly copy to Google Drive is a later idea and needs its own design.

## Change log

- 2026-12-26: created; the same day two findings of the automated review, and nappy photos left out of the count.
