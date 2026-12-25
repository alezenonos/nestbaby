# Report: Run the backup weekly instead of nightly

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (awaiting review) |
| Related | branch `claude/project-thread-ygtje2` |

## Task

Alexandros, 2026-12-25: "could nightly backup also happen weekly? do we really need nightly today?",
then "weekly is fine. once we have many customers we ll revisit our approach". Goal: copy the database
once a week, and keep everything that depended on a nightly run correct.

## Context

The backup workflow ran every night at 00:30 UTC. Its monthly copy was made only on the 1st of a
month, and a weekly run would miss that date about six times in seven. The bucket deletes `daily/`
and `monthly/` copies after 40 days and refuses deletes for 30 days. Several documents said
"nightly": the privacy policy, the runbook, README, the assessment plan, the 0.1.0 sign-off, the
blueprint and the photos design.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How often | nightly; weekly | Weekly, revisit with many families | One family, little data | Alexandros |
| Which day | any | Monday 00:30 UTC (02:30 Nicosia) | The copy holds the whole weekend | Agent |
| Monthly copy | on the 1st; first run of the month | First run of the month (days 1 to 7) | A weekly run rarely lands on the 1st | Agent |
| Folder name | rename `daily/` to `weekly/`; keep it | Keep `daily/` | The bucket's lock and 40-day rules name it; renaming needs owner changes in storage | Agent |
| Old wording in signed records | rewrite; mark the change | Mark it ("nightly until 2026-12-25") in the sign-off, plan, blueprint and design | Keeps what was signed readable | Agent |

## What was done

- `.github/workflows/backup.yml`: renamed "Weekly backup", runs Mondays at 00:30 UTC, keeps the
  monthly copy on the first run of each month, and its failure issue says "weekly".
- Wording changed from nightly to weekly in the privacy policy (GitHub row), runbook, README, CI step
  names, `check-photos.sh`, `drill.sh` and `test.sh` comments, the assessment plan (C6), the 0.1.0
  sign-off (C6), the blueprint and the photos design.
- Migrations that say "nightly job" in comments are left alone: applied migrations are never edited.
  Past reports are left as written.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The workflow file is valid | YAML parse; CI parses it on push | parses | parses | STATIC | PASS |
| `cron: "30 0 * * 1"` means Mondays 00:30 UTC | cron syntax (minute hour day month weekday; 1 = Monday) | Monday | Monday | STATIC | PASS |
| The monthly test picks days 1 to 7 | `date -u -d 2026-12-07 +%-d` gives 7, and `-le 7` holds | true for 1 to 7 | 7 | STATIC | PASS |
| Nothing else breaks | `scripts/local-ci.sh` (detekt re-run after a Maven 429) | all green | all green; emulator and live sync skipped | ISOLATED | PASS |
| A scheduled weekly run uploads a copy | next Monday's run | file under `daily/` | not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- The photo check now runs weekly too, so a stuck hourly photo clean-up is noticed within a week, not a day.
- With 40-day expiry there are about five or six copies, four of them inside the 30-day lock.
- Revisit the schedule when many families use the app.

## References

- `docs/runbooks/restore-from-backup.md`, `docs/legal/privacy-policy.md`

## Change log

- 2026-12-25: created.
