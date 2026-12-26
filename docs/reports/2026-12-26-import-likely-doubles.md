# Report: the import points out records already in the log

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, waiting for the owner's review |
| Related | Branch `claude/project-thread-ucxqoh`, design `docs/superpowers/specs/2026-12-21-import-design.md` |

## Task

He logs in both this app and the other one, and asked what happens to duplicate entries. Offered an import that spots
likely doubles, "such as the same kind of entry at nearly the same time", and asks before adding them, he said yes.

## Context

A record that came from the other app is recognised by its id, so choosing a newer file never doubles it. A feed logged
by hand in both apps has two unrelated ids, so it came in as a second feed and the day's totals were too high. The
import design named this as a known limit.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Whether to spot doubles | Leave as is; spot and ask | Spot and ask | His answer | Owner |
| "Nearly the same time" | 5, 15, 30 minutes | 15 minutes | A feed is often written down a few minutes late; feeds are usually hours apart | Agent, for him to confirm |
| What must match | Time and kind only; amounts too | Kind, plus what makes it another event: milk, side, dirty or not, name, reading | Amounts are typed twice and rounded. A temperature taken again is a real second one | Agent |
| How to ask | One question for all; a tick per record | A tick per record, ticked at first | Nothing to do when the app is right, and one wrong guess can be put right alone | Agent |
| What to compare with | Records logged by hand; everything in the log the file does not have | Everything the file does not have | Also catches records brought back from a saved copy; the file tells its own records apart | Agent |
| Remember the answer | Store it; ask again next time | Ask again | Needs no database change, and a wrong choice can be undone by choosing the file again | Agent |

## What was done

- `importing/LikelyDouble.kt`: finds the pairs, the nearest in time first, each record used once.
- `importing/ImportFlow.kt`: the summary holds them, leaves them out unless unticked, and does not ask for the milk of
  a bottle that is left out. `ImportTable.logged` gives the log's entries.
- `ui/importing/LikelyDoubles.kt`, `ImportText.kt`: an "Already in the log?" list, and the end says how many were left out.
- README and the import design.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Pairs follow the design's table, at 15 minutes and not at 16 | `LikelyDoubleTest`, seen failing first | As the table | As expected | ISOLATED | PASS |
| Ticked records stay out, unticked ones come in, the log is not changed | `ImportFlowTest`, seen failing first | 1 added, 1 left out | As expected | ISOLATED | PASS |
| The screen looks right | `ImportDoublesScreenshot`, looked at | Both records readable, one unticked | As expected | ISOLATED | PASS |
| The other suites | `scripts/local-ci.sh` | Pass | See the pull request | ISOLATED | See the pull request |
| The real database query behind `logged` | Reuses the Timeline's query; not run here | | | | NOT_ASSESSED |
| A real export with real doubles, on a phone | Not tried | | | | NOT_ASSESSED |

## Outstanding / next steps

- Doubles already brought in by an earlier import stay; they can be deleted one by one.
- Memories, allergies and conditions are not compared.
- He may want another limit than 15 minutes (`NEARLY` in `LikelyDouble.kt`).

## References

- `docs/reports/2026-12-21-import-history.md`

## Change log

- 2026-12-26: created. After the review, every likely double can be seen, 100 at a time.
