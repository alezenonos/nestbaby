# Report: The timeline follows a time zone change

| | |
|---|---|
| Date created | 2026-12-20 |
| Last edited | 2026-12-20 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (PR open) |
| Related | Codex thread on PR 67; reminders time zone fixes in PR 67 and PR 69 |

## Task

A review comment on PR 67 found that the saved entries keep the times they were built with on the old
clock until the database next changes, if the app stays open through a time zone change. The timeline
shows old-zone times until then, and reminders can compare them with times already on the new clock
and ring twice for one gap. Alexandros chose to fix it as its own small PR (decision card,
2026-12-20).

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where to fix | Reminders compare moments; the entry store rebuilds | The entry store rebuilds its book when the time zone changes | The stale times are the store's; the timeline is wrong too | Alexandros chose a separate PR; approach is the author's call |
| How the store hears of it | Poll the zone; a system broadcast | The system's time zone broadcast, registered while the app runs | No polling; only the system can send it | Author's call |

## What was done

- `logbook/DatabaseEntryStore.kt`: a `zoneChanges` flow; each emission rebuilds the book on the current
  clock.
- `TimeZoneChanges.kt`: the flow over the system broadcast, not exported.
- `NestBabyApplication.kt`: passes it to the store.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| After a zone change entries show on the new clock (14:00 Nicosia = 12:00 London in winter) | `DatabaseEntryStoreTest` | Time zone rules | Pass | ISOLATED | PASS |
| Style, lint, unit tests, coverage, mutation, screenshots, build | `scripts/local-ci.sh` | All pass | See the PR's results comment | ISOLATED | See PR |
| The broadcast arrives on a real phone | Manual: change the time zone with the app open | Timeline times shift | Not run (no device here) | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Device check as above.
