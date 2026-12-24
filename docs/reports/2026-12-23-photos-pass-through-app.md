# Report: photos only pass through the server, app part

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`; the server part, `2026-12-23-photos-pass-through-server.md` |

## Task

"We don't really want to keep private information in the form of a photo of babies. The minimum possible the
better." The server part removes a photo's files once every parent's phone says that it has the photo. This part makes
the phones fetch, say so, and protect what are now the only copies.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When the full photo is fetched | on a tap; in the background | in the background | The server can let go of it only once the other phone has it | Human (2026-12-23), in the design |
| A family with one parent | upload and wait; keep on the phone | keep on the phone | Nobody to pass the photo on to, so nothing for us to hold | Human (2026-12-23), in the design |
| Signing out | clear silently; warn | warn with the number of photos, and say to save a copy | Signing in again may not bring them back | Human (2026-12-23), in the design |
| When the server ends the sign-in | clear, as for the log; keep the photos | keep them, encrypted, for the same parent | Nobody was warned, and an only parent would lose every photo | Agent |
| How a saved copy finds its photo | by the other app's name; by the id in the file's name | the id, then the name | "Save a copy" already ends each file name with the id | Agent |
| Version of the policy | a new date; the same one | the same, 2026-12-24 | No account has agreed to it yet (0 on the live server, 2026-12-23) | Agent |

## What was done

- `photos/`: `PhotoTransfer` fetches both copies and confirms; `PhotoSaver` (moved out of `FamilyPhotos`) also brings
  a photo back; `PhotosOwner` remembers whose the photos are.
- `SignOutGuard` counts the photos on the phone. The memory's page says when a photo is on neither side.
- `SavedPhotosFlow` also takes the photos folder of a saved copy for memories that are still in the log.
- Privacy policy, terms, delete-account page, README and designs.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A phone confirms only photos it has in full, and tries again when the server did not hear it | `PhotoHandoverTest` | as the design says | as expected | ISOLATED | PASS |
| One parent's photos wait on the phone and upload when another parent joins | same | same | as expected | ISOLATED | PASS |
| A saved copy brings back a lost photo and changes no record, also for an only parent | `PhotoHandoverTest`, `SavedPhotosFlowTest` | same | as expected | ISOLATED | PASS |
| Signing out says how many photos leave; a sign-in that ends by itself keeps them for the same parent only | `SignOutGuardTest`, `PhotosOwnerTest` | same | as expected | ISOLATED | PASS |
| A damaged copy is fetched again before the phone says that it has the photo | `PhotoHandoverTest` | same | as expected | ISOLATED | PASS |
| Clearing the log while photos are being brought in step deletes no photo, and a chosen sign-out still takes them | `PhotoHandoverTest`, `PhotosOwnerTest` | same | as expected | ISOLATED | PASS |
| The changed screens look right | three screenshot tests, looked at | the design's texts | as expected | ISOLATED | PASS |
| A photo reaches the other phone by itself, against the live server | `C1_aPhotoAddedOnOnePhoneOpensOnTheOther`, hand-started CI | both copies arrive | not run yet | DEPLOYED | NOT_ASSESSED |
| A saved copy brings photos back on a real phone | by hand | each photo on its memory | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A parent's new phone starts without the older photos until a saved copy is brought back (accepted by the human
  partner, 2026-12-23).
- Photos added but not yet synced are lost when the server ends the sign-in, as unsent entries are.
- With two parents, a photo lost from the phone that added it before it was uploaded shows as still on its way, and a
  saved copy does not bring it back. Signing out warns about it first.
- A photo stays on the server while the other parent's phone has not opened the app.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, Passing through.

## Change log

- 2026-12-23: created.
