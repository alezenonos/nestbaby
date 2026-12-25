# Report: the release build finds the reports key

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-up9vt9`, PR 116 and 120 (the reports and their policy) |

## Task

"How do i see the analytics?" There were none: the secret is saved as `NESTBABY_REPORT_KEY`, and the release
workflow read `NESTBABY_REPORTS_KEY`. Asked to add it again, the human said: "Why don't you use this one instead?"

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Which name wins | save the secret again; read the saved name | read the saved name | No second trip to find the key | Human |
| How far to rename | the secret only; also the build's own setting | the secret only | The setting works, and local builds may use it | Agent |

## What was done

- `.github/workflows/release.yml`: both release builds read the secret `NESTBABY_REPORT_KEY`.
- The runbook names that secret and says how to see that a build got it.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The key was missing before | logs of release runs 51769313008 and 51791749529 | `***`, as for the other secrets | blank | INTEGRATED | FAIL |
| No workflow reads the old secret name | search for `secrets.NESTBABY_REPORTS_KEY` | none | none | STATIC | PASS |
| A build gets the key | the log of the next release run | `***` | not run yet | INTEGRATED | NOT_ASSESSED |
| Reports arrive | the runbook's live check | the summary appears in the service | not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A new test build after the merge, a look at its log, then the live check.

## Change log

- 2026-12-25: created.
