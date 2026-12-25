# Report: memories as an album, with festive touches

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-42kr9k`, `docs/superpowers/specs/2026-12-25-memory-album-design.md` |

## Task

Memories had "a lot of empty space" and were "not as exciting" as hoped. From three drawn looks the human partner chose
the album. They then asked for an optional festive vibe by the date ("Christmas or Easter or summer"), and chose to
have it built together with the album.

## Context

Memories were a list of cards, one under another, and a page with a photo and two large buttons. The whole-photo fix
(report 2026-12-25 whole memory photos) was already in.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Look | album; big photos; baby book | album | Shows many moments at once and fills the screen | Human |
| Festive touches | with the album; later; not at all | with the album | One change to the same screens | Human |
| When it merges | before the first store version; after | after | The first version ships without it | Human |
| What is chosen first on the form | the suggested touch; none | none | It is an opt-in | Agent |
| Which touches, and their dates | see the design | birthday, Christmas, Easter, summer | A small set that fits most families; each can be turned off | Agent |
| Which Easter | Orthodox; Western; both until chosen | both until chosen | The app cannot know which a family keeps | Agent |
| Where the family's answers live | each phone; the baby's row | the baby's row | Both parents see the same, as with the growth curves | Agent |
| How a switch saves | the whole choice; one answer at a time | one at a time, from the saved list | Quick taps, or the other parent's change, are not undone | Agent, after review |
| Age over a year | "1 year, 2 months"; "1 year and 2 months" | the second, with weeks and days early on | Asked for the rest of the app the same day | Human |

## What was done

- `logbook/Album.kt`: months, ages, a memory's place in the album, the memory before. `logbook/Festive.kt`: the
  touches, Easter dates, what is suggested and how the answers are saved.
- `ui/MemoriesScreen.kt`, `ui/MemoryScreens.kt`, `ui/AlbumPlace.kt`, `ui/FestiveViews.kt`: the album, the page, the
  form's choice, the Family tab's switches and the four drawn decorations.
- `supabase/migrations/20261225150000_festive_touches.sql`: `memory.festive`, `child.festive_off`, `child.easter`.
- The synced tables, the import and the saved copy carry the touch.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Ages, months and suggestions follow the design | unit tests `AlbumTest`, `FestiveTest` | the design's table; Easter dates from python-dateutil | pass | ISOLATED | PASS |
| Two quick switches are both kept; Easter alone leaves the switches | unit tests in `FestiveTest` | both answers saved, one column each | pass | ISOLATED | PASS |
| Only the four touches can be stored, by parents only | `supabase/tests/run.sh` on a throwaway database | other values and a guest's change refused | pass | INTEGRATED | PASS |
| The screens match the drawings, also at the largest font size | screenshot references, looked at one by one | photo whole, decoration never over it, nothing cut | as expected | ISOLATED | PASS |
| Code style, lint, coverage, screenshots | `./gradlew ciQuick` | green | green | STATIC, ISOLATED | PASS |
| Mutation strength | `./gradlew :app:pitestDebug` | at least 90% | 90% | ISOLATED | PASS |
| The album opens at a memory just added | - | the new memory is in view | not run on a device | - | NOT_ASSESSED |
| The live database has the new columns | read back after applying | three columns, their checks, no memory changed | as expected | DEPLOYED | PASS |
| A touch, and taking it off, reach the other phone | two-phone test on GitHub (`C1_aMemoryWrittenOnOnePhoneShowsOnTheOther`) | the same on both | runs on GitHub only; see the pull request | - | NOT_ASSESSED |

The screenshot run found that opening a memory would have crashed: a `return` out of Compose's `key` compiled to a
broken method. It is now an ordinary function with an ordinary return.

## Outstanding / next steps

- The migration is live since 2026-12-25, with the owner's yes, recorded there as version 20261225150335.
- Merge only after the first store version is on the owner's phone.
- Try it with real photos on a phone.
- `ageText` gets the same wording for ages over a year in a change of its own; the album should then use that function.

## References

- `docs/superpowers/specs/2026-12-25-memory-album-design.md`

## Change log

- 2026-12-25: created.
