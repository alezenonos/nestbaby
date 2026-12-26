# Report: the release gate says when it only waits for the owner's check

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude Opus 5.6 (Claude Code) |
| Human partner | Alexandros Zenonos |
| Status | Complete, waits for the owner's review |
| Related | PR 154, branch `claude/project-thread-ht173e`; design `docs/superpowers/specs/2026-12-18-release-gate-design.md` |

## Task

The owner asked "Why release gate always fail on ci?" and said yes to making it say "waiting for
your check". Goal: a run whose only gap is the QA record must not look like a failure, while the
gate stays exactly as strict.

## Context

QA needs a test build, and the test build comes from a hand-started Release run, so every such run
ends before a QA record can exist. The gate then failed in red with every suite green, which looked
the same as a real problem.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Whether to show waiting apart from failing | Keep red; say "waiting for your check" | Waiting | Red should mean something is wrong | Owner |
| When it counts as waiting | Any QA gap; only a missing record with no other reason | Only the missing record, alone | A blocking finding or a record without a candidate is a real problem | Agent |
| A tag without a record | Waiting; failing | Failing | A tag is a request to release, so a missing record is an error there | Agent |
| How the bundle job knows | The gate job's result; an explicit decision | Both: success and the word `allowed` | The gate job is now green in two cases, so its result alone would let a waiting release through | Agent |
| How it shows | Only the report text; a job named "Waiting for your check" as well | Both | A green run must not be read as "released" | Agent |

## What was done

- `tools/release_gate/gate.py`: a third outcome, exit 3, when the missing QA record is the only
  reason. Exits 0, 1 and 2 mean what they did.
- `.github/workflows/release.yml`: the gate job hands on its decision, a hand run that waits is not
  a failure, a labelled job shows the wait, and the bundle job requires the decision `allowed`.
- Seven new tests in `test_gate.py`; README, `docs/releases/README.md` and the design updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Waiting only when the missing record is the sole reason | `python3 -m unittest discover -s tools/release_gate` (new tests seen failing first) | All pass | 79 passed | ISOLATED | PASS |
| The workflow's `Decide` step maps outcomes as designed | That step's own script, taken from the workflow file, run on made-up results for 8 cases | Hand run without a record: waiting. Tag without one, failed suite, missing suite, blocking finding: fails with no decision. Record and all green: allowed | As expected | ISOLATED | PASS |
| On GitHub a waiting run is not red and builds no bundle | Release run started by hand on the branch | Gate green, "Waiting for your check" runs, bundle job skipped | As expected: run 51844507869 on 4276c46, with every suite green, mutation testing and the update check included | INTEGRATED | PASS |
| With a record, the bundle is still built | Release run with a committed QA record | Bundle job runs | No record exists yet | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- No automated review ran on the PR: the reviewer had reached its usage limit.
- The last row is first exercised by the v0.1.0 release itself.

## References

- `docs/releases/README.md`

## Change log

- 2026-12-25: created.
