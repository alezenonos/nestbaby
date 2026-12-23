# Report: photos on memories, the app

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | PR 108, branch `claude/project-thread-xn3qn6`, PR 99 (server), PR 100 (backup) |

## Task

Part 3 of the approved photo design: a parent adds a photo to a memory and the other parent sees it.

## Context

The server could hold photos and the nightly job could back them up, but the app could not add or show any.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who can open the photos | in the design | the server keeps the family's key | Sign in and they open | Human (2026-12-22) |
| Photos per memory | in the design | up to 5, held by the app | Two parents adding at once are never refused | Agent, in the approved design |
| The small copy | 480 pixels; 960 | 960 | 480 is less than half the width of a card on a phone's screen, so it looked soft | Agent |
| When files upload | while the app is open; a background job | while it is open | No new library or permission. A photo waits, and says so, until the app is next opened with signal | Agent |
| Files on the phone | open; encrypted | encrypted as in the store | One form everywhere, and the design asks for it | Agent |
| Signing out with photos waiting | as before; warn | they count in the warning, and in the check before deleting an account | The record alone does not save the picture | Agent |
| A picture that has not arrived | text; plain tile | plain tile | The design asks for a placeholder, never an error | Agent |

## What was done

- `photos/`: encrypting, the phone's files, the family's keys, adding, uploading and downloading with retries,
  reading pictures and the phone's key storage.
- `sync/backend/`: the photo table, the file store and the key function. The file store library is new, at
  the version of the backend libraries already used; `exifinterface` is new, for turning pictures on Android 8.
- `ui/`: photos on the memory form, card and page, and one over the full screen.
- `NestBabyApplication`: wiring; photos are cleared at sign-out and when a parent is removed.
- The restore runbook's settings table, which a blank line had split in two.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A photo shows at once, uploads after its record, and opens on the other phone | `FamilyPhotosTest` with a stand-in server | as the design says | as expected | ISOLATED | PASS |
| Without signal it waits and is retried | same | uploaded once the signal is back | as expected | ISOLATED | PASS |
| Only encrypted files leave the phone | `FamilyPhotosTest`, `PhotoLockTest` | the picture cannot be found in the file | not found | ISOLATED | PASS |
| A changed, swapped or wrongly keyed file does not open | `PhotoLockTest` | refused | refused | ISOLATED | PASS |
| A guest gets no photos | `LogContextsTest` | none | none | ISOLATED | PASS |
| The screens look as designed | five new screenshot tests, looked at one by one | the design's list | as expected | ISOLATED | PASS |
| Style, lint, unit tests, 80% coverage, 90% mutation strength, screenshots | `scripts/local-ci.sh` | none fails | none failed; database, emulator and two-phone suites not run here | ISOLATED | PASS |
| A picture loses its place, is turned upright and fits both sizes | `PhonePicturesTest` on an emulator | no place, 2048 and 960 | not run in this container | INTEGRATED | NOT_ASSESSED |
| The phone's key storage seals and opens the keys | same | opens; a damaged copy does not | not run in this container | INTEGRATED | NOT_ASSESSED |
| A photo added on one phone opens on the other, over the real services | `C1_aPhotoAddedOnOnePhoneOpensOnTheOther` | opens; gone after the delete | needs the live sync setting | DEPLOYED | BLOCKED |
| Pictures from a real camera on a real phone | by hand | clear, right way up | not run | DEPLOYED | NOT_ASSESSED |

## Review

The review before the pull request found ten points. All are fixed; those a unit test can reach got a failing
test first, and leaving the family, the phone's key storage and the photo on show are fixed without one.

- Leaving the family, or signing out just after saving, could lose photos still on their way without a word.
- A photo could be saved without its "waiting" mark on a full phone, and never upload.
- A damaged file on the phone stayed a placeholder; it is now fetched again, and files are written safely.
- A damaged keys file, or a failing gallery app, could close the app.
- Two parts of the app could each make the phone's own key at first use, and lose the first one.
- A photo that cannot be opened was downloaded again and again.
- After signing in again, the family's key was not asked for until it was needed, which could be offline.
- A photo that arrived while the parent was writing could open over the form and lose the text.

The automated review on the pull request found two more, both fixed:

- Saved photos were read and decrypted on the screen's thread, which could make scrolling stutter.
- On Android 8 a mirrored photo stayed mirrored. The emulator tests now also run that older path.

## Outstanding / next steps

- **Before the two-phone test can pass:** the sync setting that sends photo records to phones must be live.
- **Before a release with photos:** the backup's live steps (report 2026-12-23 photos backup) and the privacy
  policy pages with their version (part 5).
- The backup's check that a copied photo opens with the backed-up key: its own change, next.
- Attaching photos saved from the other app (part 4), and photos in "Save a copy" (part 5).

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`.

## Change log

- 2026-12-23: created.
