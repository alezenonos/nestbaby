# Report: files for a print studio

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Design `2026-12-25-print-studio-design.md`; follows report 2026-12-25 full-size photos |

## Task

"Our memory keepsake idea should be really good quality so that can be exported and send to a studio to print in HD."
Read as: ticked memories become files that a photo book service or a photo lab can print well.

## Context

Memories could be printed or saved as a PDF from the phone's print screen, on its paper sizes. Words were part of a
JPEG, the file did not say which colours it meant, and there was no room to cut.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Build it with full-size photos | | yes | Asked for good enough for a studio, then chose the photo size | Human |
| Sharp words | outlines; a picture at 600 dots an inch | the picture | The phone gives no outlines for emoji; Greek and emoji look as in the app. Differs from the outlines first proposed | Agent, not confirmed |
| Page sizes | | 10 × 15 cm, A5, A4, A3, 20 × 20 cm, 30 × 30 cm, and any other typed in cm | The six are common at the services looked at; "any size available at the studio" | Human asked for any size; agent chose the six |
| Limits of a typed size | | 5 to 150 cm a side | From a small card to the largest posters and canvases | Agent, not confirmed |
| Paper above A3 | 300 dots an inch, over 500 MB for the largest; fewer dots | fewer, as many as A3 has in all | Fits in a phone's memory; large paper is seen from further away | Agent, not confirmed |
| Room to cut | 3 mm; an eighth of an inch | 3 mm | European services ask for it; the other is 0.2 mm more | Agent |
| PDF/X, a cover file | build; leave out | leave out | One of five services needs PDF/X; covers differ for each | Agent, not confirmed |

## What was done

- `PicturePdf` puts several pictures on a page, says where to cut and carries the colour profile. `PagePicture` packs
  words exactly and reads the profile from the phone's own JPEG files.
- `PrintedPages` (out of `MemoryPrintAdapter`) draws words at 600 dots an inch, for home prints too, and gives pages as
  JPEG pictures.
- `StudioSaver` and `StudioScreen`: the choice, the progress, Cancel, and nothing left behind when it does not finish.
- A review of the diff found eight faults in the saving, fixed here: among them a second export mixed up with one just
  cancelled, small copies printed without a word, an older file damaged without a word, and two albums in one folder.
- A second review found four more, fixed too: a failure while the parent was elsewhere was not shown later, an empty
  folder stayed after a cancel, the first picture's page was not counted, and a tapped reminder hid the question.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The PDF is well formed, with a cut box and one profile | `PicturePdfTest`; a sample read with poppler | the PDF format | passed; poppler shows trim 8.5 points in and ICC pictures | ISOLATED | PASS |
| Every standard size is 300 dots an inch, and larger paper has no more dots than A3 | `StudioChoiceTest` | millimetres over 25.4, times 300 | passed | ISOLATED | PASS |
| A whole album or nothing | `StudioSaverTest` | the design | passed | ISOLATED | PASS |
| The phone's own reader opens the files | `StudioPagesTest` on an emulator | the design | see the pull request | INTEGRATED | NOT_ASSESSED |
| A studio takes the files and they print well | | | not tried | | NOT_ASSESSED |

## Outstanding / next steps

- Order one small print from a real studio before relying on it.
- On a phone that cannot print, the print screen is hidden, and this with it.

## Change log

- 2026-12-25: created.
- 2026-12-26: any other size, typed.
