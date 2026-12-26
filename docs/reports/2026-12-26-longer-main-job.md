# Report: More time for the main CI job

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | branch `claude/project-thread-ral44k` |

## Task

Alexandros asked to merge every open feature first and then make the build. The main CI job, which
includes the mutation tests, must have time to finish on the way there and in the release run.

## Context

Mutation testing grows with the code. On 26 December the job took 28 minutes on a run started at
09:07 UTC and 37 to 44 minutes on the later ones, with a limit of 45. The branches still in the
queue add more code.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to stay inside the limit | Raise it; run mutation tests on several threads; check less code | Raise it to 90 minutes | It cannot change what the tests check. More threads can turn slow tests into timeouts, so that needs its own trial | Agent, for the owner's review |

## What was done

- `.github/workflows/ci.yml` and `.github/workflows/release.yml`: the job that runs lint, tests and
  mutation may take 90 minutes instead of 45. No other job changed.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Both files are valid YAML and only the two limits changed | Parsed with Python; diff read | Two limits of 90, nothing else | As expected | STATIC | PASS |
| A run longer than 45 minutes finishes | A full run on GitHub that takes that long | Ends by itself, not cancelled | Not seen yet | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Try PIT's `threads` setting: it uses one thread by default, and the runner has several cores.

## Change log

- 2026-12-26: created.
