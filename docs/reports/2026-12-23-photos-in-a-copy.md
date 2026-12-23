# Report: photos in "Save a copy"

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`, PR 97 (save a copy), PR 109 (saved photos) |

## Task

The photo design changes "Save a copy" before photos are released: the copy has to hold the photos too.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| That photos are in the file | in it; left out | in it, in a folder | Said in the blueprint and the photo design | Human (2026-12-19), in the blueprint |
| Which size | small; full; both | full | The small one can be made again from it | Agent |
| A photo that cannot be fetched | fail the copy; leave it out | leave it out and say how many | A copy without one photo is better than none | Agent |
| When photos are fetched | while the file is written; before | before | An older copy is emptied only once everything is on the phone. No readable picture is kept on the way: they stay encrypted until written | Agent |
| How photos come back | read from the zip; from the unzipped folder | from the unzipped folder | The folder step exists already. Reading pictures out of a zip on a cloud drive means reading it from the start for each | Agent |
| Names of the files | as in the other app; new ones | the memory's day and the photo's id | Never the same twice, in order of day, and safe as a file name | Agent |

## What was done

- `exporting/FamilyCopy.kt`: a `photos` folder, and memories name their photos as the files are named.
- `exporting/CopyFlow.kt`: fetches the full photos one at a time, then writes the file as it goes instead of
  building it in memory. Signing out at any point leaves no copy that looks whole.
- The copy screen shows progress, how many photos are in the file and how many are not. The import screen says to
  unzip a copy and choose its folder.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The copy holds each photo, named as its memory says | `FamilyCopyTest` | one file for each | as expected | ISOLATED | PASS |
| A memory brought back names the files of the copy | `SavedCopyTest` | the same names | as expected | ISOLATED | PASS |
| A photo that cannot be fetched is counted and the rest saved | `CopyFlowTest` | counted | as expected | ISOLATED | PASS |
| Signing out while photos are fetched or written leaves nothing behind | same | an older file untouched, a new one removed | as expected | ISOLATED | PASS |
| The screens read well | two new and five changed screenshots, looked at | plain words, nothing cut off | as expected | ISOLATED | PASS |
| Saving with photos to a cloud drive, unzipping and bringing back | by hand on a phone | every photo on its memory | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Try it once on a real phone, with a cloud drive.
- A photo removed from a memory that is still here does not come back from a copy.
- The privacy policy has to cover photos before a release with them.

## References

- Designs `docs/superpowers/specs/2026-12-22-save-a-copy-design.md` and `2026-12-23-photos-on-memories-design.md`.

## Change log

- 2026-12-23: created.
