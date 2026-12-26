# Report: keep photos at the size the camera took them

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review; the server change is live) |
| Related | Branch `claude/project-thread-0bm4os`, design `2026-12-23-photos-on-memories-design.md` |

## Task

"Our memory keepsake idea should be really good quality so that can be exported and send to a studio to print in HD."
Read as: photos must be kept large enough to print sharp on a studio's pages. This is the first of two changes; the
second adds a file made for print studios.

## Context

The app kept a copy of each photo of at most 2,048 pixels, saved at JPEG quality 85. On an A4 page with a white border
that is 280 to 290 dots an inch, and about 200 on A3; studios ask for 300. The original was never kept.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Size of the kept photo | 2,048 pixels; 3,200; full camera size | full camera size | Best for large prints | Human, on a card that named the cost |
| Largest | no limit; 6,000 pixels | 6,000 pixels, 27 megapixels | A 50 megapixel picture takes 200 MB of memory. The usual 12 and 24 megapixels stay whole | Agent, not confirmed |
| Kept file | the original without its details; drawn again | drawn again, at quality 92 | Every picture type works, and nothing hidden can slip through | Agent |
| Largest file on the server | 3 MB; 10 MB | 10 MB | Room for 24 megapixels | Human (2026-12-26) |
| Waiting on the server per family | 50 MB; 200 MB | 50 MB, about 13 photos | Kept as it was; 200 MB was recommended | Human (2026-12-26) |
| Photos already in the app | | stay as they are | The app never had the originals | |

## What was done

- `PhotoFiles`, `PhonePictures`: the full copy is up to 6,000 pixels, at quality 92, or lower when it would be over
  10 MB. A phone without the memory for that keeps 2,000 pixels rather than nothing.
- `PictureBytes`: pictures are read no larger than the screen or the printed page needs, for a full photo takes 50 MB
  of memory or more.
- `Backend`: a photo may take five minutes to upload or download, was two.
- `20261225190000_full_size_photos.sql`: a file may be 10 MB.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| 12 and 24 megapixel photos keep their size; larger ones fit 6,000 | `PictureSizeTest` | the design | passed | ISOLATED | PASS |
| A photo keeps its size and loses its place; read by halves for the screen | `PhonePicturesTest` on an emulator | the design | passed, GitHub run 51851691476 | INTEGRATED | PASS |
| Sixty photos of 4 MB reach a parent who joins, over the 50 MB limit, in about five hours | `SecondParentJoinsTest` | every photo on both phones, none on the server | passed | ISOLATED | PASS |
| The server takes files up to 10 MB, and 50 MB a family | `photo_limits.test.sql` on a throwaway database | the design | passed | ISOLATED | PASS |
| Real photos, their size and their speed on a phone | | | not tried | | NOT_ASSESSED |

## Outstanding / next steps

- Room on the server comes once an hour, so a parent who joins a family with many full-size photos gets about 13 an
  hour while both apps are open.
- The file for print studios is the next change.
- Three to five megabytes a photo is an estimate; measure it on his phone.

## Change log

- 2026-12-25: created.
- 2026-12-26: the waiting limit stays at 50 MB; merged with `main`.
