# Report: Remaining work and docs refresh

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | branch `claude/project-thread-093ayi` |

## Task

The human partner asked whether the reference analysis of memories had been read, whether the
listed features have a plan and a design, why a paid backend plan is needed and whether there are
free alternatives, and to plan everything still pending while bringing the README, docs and visuals
up to date.

## Context

Steps 1 (sync proof), 2 (accounts and family, with invite status merged in PR 36), 3 (logging) and
5 (reminders) of the blueprint are merged. The Memories tab still shows the draft's sample memories, also for a signed-in parent; the
server's memory table and its access rules exist and sync. A breastfeed timer runs, but its state
lives on the phone that started it, so the other parent does not see a feed in progress (journey J3
and the sync design describe a shared one). The backup plan chose a paid hosted plan plus our own
nightly copy before the first family's data.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to present the plan | A long document; a one-page visual with the repo docs updated | One-page visual kept outside the repository, plus small edits to the README, scope and blueprint | The human partner asked for visuals first and plain language | Agent, following a standing preference |
| Where the status of each step lives | A new roadmap document; a column in the blueprint's build order | A status column in the blueprint | One page to check work against, no second list to keep in step | Agent |
| Paid backend plan | Paid plan now; free plan plus our own nightly copy; decide later | Free plan plus our own nightly encrypted copy and a restore test; a paid plan when another family joins, photos near the storage limit, or a pause happens | The free plan's real gap is backups; our own copy is planned either way | Human partner, 2026-12-19 (decision card) |

## What was done

- `README.md`: the status now says the Memories tab shows sample memories and that a running
  breastfeed timer shows only on the phone that started it.
- `docs/superpowers/specs/2026-12-18-product-scope.md`: reminders moved out of "Next".
- `docs/superpowers/specs/2026-12-18-app-blueprint.md`: a status column on the build order, and
  the backup decision, and an open question on the shared feed timer.
- A one-page visual of the remaining work, kept outside the repository.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The Memories tab shows sample memories when signed in | Read `ui/NestBabyApp.kt` | Real memories (blueprint step 4) | `MemoriesScreen(sampleMemories)` for every parent | STATIC | PASS (gap confirmed) |
| A running feed is not shared between phones | Read `logbook/RunningFeed.kt` and its users | An open entry the other phone sees (sync design, live feed timer) | Timer state held in the screen, not saved as an entry until stopped | STATIC | PASS (gap confirmed) |
| Step statuses in the blueprint match `main` | Read `git log origin/main` and the merged reports | As written in the column | Match | STATIC | PASS |
| Docs build and lint | Not run; documentation only | n/a | n/a | n/a | NOT_ASSESSED |

## Outstanding / next steps

- Design and build the nightly encrypted copy and a restore test (closes C6 in the assessment plan).
- Memories (step 4) and the shared feed timer need a short design each before they are built.
- The private visuals (architecture, journeys, screens) still show the older build-order status.

## References

- `docs/superpowers/specs/2026-12-18-app-blueprint.md`
- `docs/superpowers/specs/2026-12-18-sync-design.md` (live feed timer)

## Change log

- 2026-12-19: created.
