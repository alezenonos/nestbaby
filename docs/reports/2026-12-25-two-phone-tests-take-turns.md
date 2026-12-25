# Report: two-phone tests take turns

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude Opus 5.5 (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | branch `claude/project-thread-ht173e` |

## Task

Make the two-phone tests take turns ("yes", 2026-12-25), because they share the same test accounts
and fail when two run at once.

## Context

On 2026-12-25 merging PR 121 started main's CI run 6 seconds before a hand-started Release run.
Both two-phone sync jobs ran from 10:18 to about 10:22 and both failed with the same assertion
(`expected DONE but was FAILED`); main's run at 10:05, alone, had passed.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How they take turns | job-level concurrency group; workflow-level; a lock in the tests | job-level group `two-phone-sync` in both workflows | Only the sync job waits; the rest of each run goes on | Agent |
| Waiting runs | default queue (one waiting, older ones cancelled); `queue: max` | `queue: max`, `cancel-in-progress: false` | No test is silently cancelled; up to 100 wait in order | Agent |

## What was done

- `.github/workflows/ci.yml` (`sync-e2e`) and `.github/workflows/release.yml` (`sync`): the same
  job-level concurrency group with `queue: max`.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Both files parse | `yaml.safe_load` | parse | parse | STATIC | PASS |
| GitHub accepts the keys | the PR's CI run starts (an invalid key stops the workflow) | starts | see PR | INTEGRATED | NOT_ASSESSED |
| Two overlapping runs take turns | a main push and a hand Release run together | the second sync job waits, then passes | not run yet | DEPLOYED | NOT_ASSESSED |

GitHub's documentation describes `queue` for concurrency in general but shows it only at workflow level;
that it works per job is from the docs' wording, not yet seen.

## Outstanding / next steps

- Watch the next main push that overlaps a Release run.
