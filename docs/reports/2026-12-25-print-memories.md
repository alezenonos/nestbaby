# Report: print memories as keepsakes

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | PR #146, branch `claude/project-thread-0bm4os`, design `2026-12-25-print-memories-design.md` |

## Task

"I would want to be able to export memories in a way to print them as they are - i.e., memories." Read as: a memory goes
on paper looking as it does in the app, one, a few or all of them, on a printer or as a PDF.

## Context

Memories could leave the app only in "Save a copy", a file for bringing data back. The album look and its festive
touches had just been built, so there was a look to print.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Layout | one memory a page; album pages; ask each time | one memory a page | Large photo and every word | Human, from drawings |
| How to print | the phone's print screen; an own PDF export | the phone's print screen | It has the printers and the paper sizes, and saves a PDF as well | Agent |
| The PDF | Android's PDF class; one picture for each page | one picture for each page | Android's class keeps every photo in memory to the end, about 700 MB for 57 memories. The cost: words in a saved PDF cannot be selected | Agent |
| Paper colour | white; the app's cream | white | No ink on the background | Agent, not confirmed |
| Order, and what is ticked at first | | earliest first; nothing ticked | Reads like a book; nobody prints an album by accident | Agent, not confirmed |
| A memory that just misses one page | second sheet; smaller type; smaller photo | photos shrink, to 60% at the least | One memory a page is what was chosen | Agent, not confirmed |
| Who wrote it | "Written by You"; the name | the name | "You" means nobody on paper | Agent |
| Turning the phone while photos are fetched | keep fetching; stop | stop; the ticks stay | Print is one tap away again, and keeping it alive needs state outside the screens | Agent |

## What was done

- `printing/`: which memories print and in what order (`PrintChoice`), where everything goes on a page of any size
  (`PagePlan`), and a PDF file written page by page (`PicturePdf`).
- `ui/printing/`: drawing a page (`PageDrawing`), handing pages to Android (`MemoryPrintAdapter`), fetching photos and
  asking about missing ones (`MemoryPrinter`), and the "Print memories" screen (`PrintScreen`).
- Print in a memory's menu, and a print button on the Memories tab; neither shows on a phone that cannot print, and
  guests have no memories.
- The festive decorations moved to `ui/FestiveBand.kt`, unchanged, so that the page draws the same ones.
- A review of the diff found four faults, fixed here: a double tap opened two print screens; a phone short of memory
  crashed; a weak signal tried the same failed download again for every preview; and Print in a memory's menu gave no
  sign while photos were fetched.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Photos keep their shape, nothing goes into the margin, no line is lost | `PagePlanTest`, five paper shapes | the design | passed | ISOLATED | PASS |
| The PDF is well formed | `PicturePdfTest` | the PDF format | passed | ISOLATED | PASS |
| One print for a double tap; cancel and "Print without them?" work | `MemoryPrinterTest` | the design | passed | ISOLATED | PASS |
| The pages look as designed, with Greek, French and emoji | `PrintScreenshotTest`, looked at | the drawings he chose from | as drawn | ISOLATED | PASS |
| The phone's own PDF reader opens what the app writes | `MemoryPrintTest` on an emulator | 4 pages, A4, red photo, words | the emulator job passed on GitHub at 359201e | INTEGRATED | PASS |
| Print is in the menu and on the tab | `PrintButtonsTest` on an emulator | the design | the emulator job passed on GitHub at 359201e | INTEGRATED | PASS |
| Style, lint, coverage, mutation testing | `scripts/local-ci.sh` at 359201e, with `main` merged in | all pass, 90% mutation strength | all passed, strength 90% | STATIC, ISOLATED | PASS |
| A real printer, real photos, "Save as PDF" on a phone | | | not tried | | NOT_ASSESSED |

## Outstanding / next steps

- Try it once on a phone: one memory saved as a PDF, then one on paper.
- Sharpness: photos are kept at 2048 pixels on the long side, about 280 dots an inch on A4 and over 300 on 10 × 15.
  Larger paper looks softer.
- A saved PDF is not encrypted; it goes where the parent saves it.

## Change log

- 2026-12-25: created.
