# Report: a first-year page to print

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Design `docs/superpowers/specs/2026-12-25-first-year-page-design.md`, plan `docs/superpowers/plans/2026-12-25-first-year-page.md`; builds on "Save for a print studio" |

## Task

After seeing sketches of three ideas, he chose "All three". This is the third: a page to print with the baby's first
year on it, a photo and the numbers. He also asked that printed keepsakes are "really good quality so that can be
exported and send to a studio to print in HD".

## Context

Parents could already print memories, one a page, at home or as files for a studio. Nothing summed up the year.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What is on the page | As sketched, or parts of it | As sketched: photo, growth, up to six numbers, feeds by month | He saw the sketch | Human |
| What counts | Everything logged, or birthday to birthday | The first day up to the day before the first birthday | It is the first year | Human (sketch) |
| Numbers nobody logged | Zero, or left out | Left out, and the page closes up | A zero would say something untrue | Human (sketch) |
| Honesty about gaps | Silent, or said | A line says who logged and on how many days | A family that logs half the days should not read it as a true total | Human (sketch) |
| Photo | Cropped to a frame, or whole | Whole, or none | Nobody's head is cut off | Agent, unconfirmed |
| Growth | Values only, or with dates | Each measurement has its dates | They are rarely taken on the birthday itself | Agent, unconfirmed |
| First photo offered | None, or a guess | The newest up to the first birthday | One tap fewer | Agent, unconfirmed |
| Other paper | A layout for each, or one | One layout, fitted in the middle | One page to check | Agent, unconfirmed |
| Studio sizes | A4 and A3, or all | Every size, typed ones too | "Might want to print at any size available at the studio" | Human |
| Small paper | Hide it, redraw the page, or say so | The screen says when the smallest words are under 8 points | It is the parent's choice, and 8 points is the least memories print | Agent, unconfirmed |
| Where things go | Worked out while drawing, or apart | Apart, in `printing/YearPlan.kt` | It can be tested without a phone | Agent |

## What was done

- The year's numbers: `printing/FirstYear.kt`, `printing/YearTotal.kt`.
- The layout: `printing/YearPlan.kt`, `printing/YearFigures.kt`; `ui/printing/FirstYearPage.kt` only draws it.
- The screen, with the photo to pick: `ui/printing/FirstYearScreen.kt`, opened from the first row of Print memories.
- Printing and the studio files are shared with memories: `PrintedPages`, `MemoryPrinter`, `StudioSaver` and
  `StudioHost` now take the page's layout and the kind of print.
- A review of the change found five problems, all fixed: a false warning that a small copy of the photo prints blurry
  on A4; a preview that never showed a photo that arrived late; the memories' studio form shown after a saved first
  year; the list flashing when the phone is turned; and "Someone" in the line that says who logged.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The numbers are right | `FirstYearTest` | Counted by hand in the tests | As expected | ISOLATED | PASS |
| Everything is in its place | `YearPlanTest` | Places worked out by hand from the layout's sizes | As expected | ISOLATED | PASS |
| The page and screens look as designed | Screenshot tests, looked at | The sketch | As expected | ISOLATED | PASS |
| Memories print as before | Their existing references | Unchanged | Unchanged | ISOLATED | PASS |
| Style, lint, unit tests, coverage, build | `./gradlew ciQuick` | Passes, at least 80% of lines | Passes | ISOLATED | PASS |
| The tests notice changes | `./gradlew :app:pitestDebug` | At least 90% | Passes, 90% | ISOLATED | PASS |
| It prints, and saves, on a phone | Emulator tests | Pages come out | They compile; not run | INTEGRATED | NOT_ASSESSED |
| It prints well on paper | A home printer, a studio | Sharp, nothing cut off | Not tried | EXTERNAL | NOT_ASSESSED |

## Outstanding / next steps

- Run the emulator tests by hand on the branch.
- Print one at home, and order one from a studio.
- The dark screen makes the app's colours follow the theme. Once it is merged, this page needs the light colours, as
  paper is white, and the row in Print memories needs the card's colour.
- The unconfirmed decisions above are the human partner's to change.

## References

- The design and the plan named above.

## Change log

- 2026-12-25: created.
- 2026-12-26: every studio size; merged with the typed sizes of the studio export.
- 2026-12-26: an imported bottle of both milks counted twice as a feed (found in review); it now counts once.
