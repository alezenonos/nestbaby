# Report: ideas for a memory's title

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | In progress: waits for the owner to review and merge, after the full test build |
| Related | PR 177, branch `claude/project-thread-61o4y5`, design `docs/superpowers/specs/2026-12-26-memory-ideas-design.md` |

## Task

"Suggestions for memories would be nice e.g. changed pumber size etc" (read as Pampers: the nappy size). The goal: a
parent who opens a new memory gets a few ideas for its title, a new nappy size among them.

## Context

The memory form opened on an empty title box. The nappy size is not kept anywhere in the app.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where to suggest | In the memory form; also after logging a new food | The memory form only | Picked from clickable sketches | Human |
| Which nappy size comes next | Store the size; read it from the title of a saved memory | Read it from the title | No change to the database or the sync settings | Agent |
| Sizes offered | 1 to 8 | 1 to 8 | Others, such as "5+", can be typed | Agent |
| Wording | The sketch's "What made us laugh today" and "A song she loves" | "What made us laugh" and "A favourite song" | A memory can have an earlier date, and the words must fit any baby | Agent |
| Leaving the size question | No way back, as sketched; a button | An "Other ideas" button | A tap by mistake would have hidden the ideas | Agent |

## What was done

- `logbook/MemoryIdeas.kt`: three sets of four ideas, and the size after the newest "Nappy size" memory.
- `ui/MemoryIdeaViews.kt`: the buttons, and the question "Which size?".
- `ui/MemoryScreens.kt`: the form shows them for a new memory while its title is empty.
- Unit tests, emulator tests, two new screenshots and one changed, the README and the design.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The ideas and the next nappy size follow the design | `MemoryIdeasTest`, written first (8 of 9 failed against stubs; the ninth checks that no idea names a first, an age, he or she) | All pass | 9 passed | ISOLATED | PASS |
| Nothing else broke, together with main at 1965a93 | `scripts/local-ci.sh` at d270fa7: style, lint, unit, coverage, mutation, screenshot, build, schema and photo suites | No suite fails | All passed. The backup script suite failed first because this container's `age` is older than the suite needs; it passed with the version `install-tools.sh` pins | ISOLATED | PASS |
| The screens match the sketch, also at the largest font | Looked at the three screenshots, drawn on Linux | Ideas under the title, nothing cut off | As expected, with the short name Mia | STATIC | PASS |
| Tapping, going back and typing work on a phone | The emulator job on GitHub, which runs `MemoryIdeasScreenTest` with the others ([run 51919971603](https://github.com/alezenonos/nestbaby/actions/runs/51919971603)) | All pass | Job passed; its log does not list the tests one by one | INTEGRATED | PASS |
| It works together with what main gained after 1965a93 | GitHub's checks on the pull request, merged with main ([run 51919972866](https://github.com/alezenonos/nestbaby/actions/runs/51919972866)) | Success | Success | ISOLATED | PASS |
| A screen reader says "Size 5" for the button 5 | By hand with a screen reader | Spoken as such | Not tried | INTEGRATED | NOT_ASSESSED |

A code review of the change found nothing to fix.

## Outstanding / next steps

- Merge after the full test build, as the owner chose.
- A very long baby name at the largest font was not drawn.
- When the dark screen (PR 155) merges, look at the buttons on it.

## References

The design named above.

## Change log

- 2026-12-26: created.
