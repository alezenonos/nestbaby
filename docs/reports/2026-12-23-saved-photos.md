# Report: attach saved photos to imported memories

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | PR 109, branch `claude/project-thread-xn3qn6`, PR 108 (photos in the app) |

## Task

Part 4 of the approved photo design: photos saved from another app attach to the imported memories by file
name, without a second import.

## Context

An imported memory keeps the names of its photos (`photo_names`), and a photo's record has room for the name it
had in the other app (`source_name`). Nothing used either.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How photos are matched | by hand; by name | by file name | The other app keeps the name when a photo is saved | Human (2026-12-18), in the design |
| When the folder is asked for | during the import; after it | after it, on the same screen | It also works for memories brought in earlier, and again for photos missed the first time | Agent |
| How missing photos are listed | file names; memory titles | memory titles | The names are long random codes that say nothing to a parent | Agent |
| Capital letters in names | must match; ignored | ignored | Phones and file apps change `.jpg` to `.JPG` | Agent |
| Folders inside the folder | read; left alone | left alone | A parent could pick a folder holding every picture on the phone | Agent |
| Ids of the new photos | made from the name; random | random | Two phones adding the same photo at once would share a record but not a key, and the photo might never open. Random ids can at worst leave a double, which a parent can remove | Agent |
| More than five photos named on a memory | allow; keep the limit | keep the limit, and say how many were left out | The design's limit | Agent |

## What was done

- `photos/SavedPhotos.kt`: matching and adding, one photo at a time. `photos/PhoneFolder.kt`: reading the folder.
- `FamilyPhotos.addSaved`, and `source_name` on the photo's record on the phone.
- `ui/importing/SavedPhotosScreen.kt`: the offer on the import screen, what was found, progress and result.
- The import summary says how to add the photos afterwards, and counts only photos of memories: those on nappies
  and vaccines are not brought in. `matchPhotos`, which only that count used, is gone.
- A fix to the photos already in the app: `BackendPhotos.download` asks for a new address each time. The two-phone
  test on `main` showed a deleted photo's file still coming back, from the delivery network's copy rather than from
  the store. It is in this change because the same test covers both.
- The two-phone photo test adds its photo this way, so it also checks that the name reaches the other phone.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Photos go to the memory that names them; missing ones are listed; nothing is added before the tap | `SavedPhotosFlowTest` | as the design says | as expected | ISOLATED | PASS |
| Choosing the folder again adds nothing twice, also when the other parent added a photo meanwhile | same | skipped | as expected | ISOLATED | PASS |
| Signing out or changing family stops the rest | same | none added after it | as expected | ISOLATED | PASS |
| The screens look as designed | five new screenshot tests, looked at one by one | the design's list | as expected | ISOLATED | PASS |
| The files in a folder are read through the phone's folder contract | `PhoneFolderTest` on an emulator | each named file, with an address | not run in this container | INTEGRATED | NOT_ASSESSED |
| The name reaches the other phone | `C1_aPhotoAddedOnOnePhoneOpensOnTheOther` | the same name | not run in this container | DEPLOYED | NOT_ASSESSED |
| A deleted photo's file is refused | same test, failing on `main` before the fix | nothing comes back | not run in this container | DEPLOYED | NOT_ASSESSED |
| A folder of photos really saved from the other app | by hand on a phone | each photo on its memory | not run | DEPLOYED | NOT_ASSESSED |

Mutation testing first failed at 89%. The added assertions bring it to 90.1%, just over the bar. About two thirds of
what survives is code Kotlin generates for background work, which no test can catch.

## Review

The review before the pull request found eight points, all fixed. The last has no unit test.

- A quick second tap on "Add" could add every photo twice.
- What a folder had for one family could be shown to the next one on the same phone.
- Memories arriving while the folder was read were missed.
- A photo whose memory was deleted meanwhile counted as added.
- A memory could get a sixth photo when it filled up meanwhile.
- Signing out at the wrong moment could leave the progress screen up for good.
- The summary promised to add photos of nappies, which are not brought in.
- Closing the app's screen ended its access to the folder, so the remaining photos failed.

The automated review on the pull request found one more, fixed with a test first: on a nearly full memory, a photo
missing from the folder could keep out one that was there.

## Outstanding / next steps

- The delivery network still holds a copy for the person who opened it, until their sign-in token runs out. The app
  does not use it; a request built by hand could. Accepting this is the human partner's decision.
- Try it once on a real phone with the family's own saved photos.
- Two parents adding the same folder at the same moment, before their phones sync, can leave doubles.
- A photo a parent removed comes back if the folder is chosen again.
- Photos on nappies and other entries are not brought in (the design leaves them out for now).
- If the phone closes the app while photos are being added, choose the folder again: the rest are added.
- Mutation testing has almost no room left. Leaving Kotlin's generated `throwOnFailure` calls out of it, as its null
  checks already are, is a change to the gate and so the human partner's decision.
- Part 5: the policy pages and their version, and photos in "Save a copy", before a release with photos.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, part 4.

## Change log

- 2026-12-23: created.
