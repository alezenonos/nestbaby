# Plan: a baby's first year on one page

Design: `docs/superpowers/specs/2026-12-25-first-year-page-design.md`. Each step: a failing test, the code, a check.

1. `printing/FirstYear.kt`: the numbers, the months, the growth, who logged, when it is offered, which photo to start
   with. Check: `FirstYearTest`.
2. `ui/printing/PrintedPages.kt`: takes any kind of page (`PrintedPage`), so that memories and this one share the
   printing. Check: the existing print tests and reference pictures do not change.
3. `printing/YearPlan.kt` and `YearFigures.kt`: where everything on the page goes, tests first;
   `ui/printing/FirstYearPage.kt`: draws it. Check: reference pictures of a full year, of a sparse one and of
   other paper; an emulator test reads the PDF back.
4. `ui/printing/FirstYearScreen.kt` and the row in Print memories; the studio screen says what it makes and offers A4
   and A3. Check: reference pictures, `StudioChoiceTest`, an emulator test that opens it.
5. README, report, review of the change, `scripts/local-ci.sh`.
