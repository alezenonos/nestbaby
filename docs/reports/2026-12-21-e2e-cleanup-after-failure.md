# Report: Two-phone tests remove their entries even when they fail

| | |
|---|---|
| Date created | 2026-12-21 |
| Last edited | 2026-12-21 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Issue #76, branch `test/e2e-cleanup-after-failure` |

## Task

From the second emulator QA run: keep the e2e tests' entries out of the family used for manual QA (#76). Alexandros chose to give manual QA its own login and family; he created the login in Supabase on 21 Dec and will sign in on the emulator once. This change is the other half: the tests stop leaving entries behind.

## Context

`TwoPhoneSyncTest` writes entries (and one memory) to the live "Test baby" family and deletes each at the end of its test. A test that fails part-way never reaches its delete, so its entry stays. The first QA run found 10 such leftovers.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Separate QA from the tests | separate QA login and family; separate Supabase project; one family with clean-up | separate QA login and family, plus clean-up | No second backend to run; the tests still tidy up after themselves | Alexandros (QA login), agent (clean-up) |
| How to clean up | delete in `finally` in each test; record ids and delete in `@After` | `@After` over recorded ids | One place, covers every test, including ones added later that record their ids | Agent |
| Which phone deletes | A; B | B | C7 signs phone A out, so A cannot delete after it; B is signed in for every test | Agent |
| A write still in a phone's upload queue (review, Codex) | server delete only; delete on the phones and drain the queues first | drain first, then the server delete | A queued insert from a failed test would upload after a server-only clean-up, and the server would have no record of its id to refuse it | Agent, after review |
| Tag test entries "[e2e]" | yes; no | no | With a separate QA family nobody sees them; renaming changes the asserted titles for no gain | Agent |

## What was done

- `TwoPhoneSyncTest.kt`: each test records the ids it writes. `@After` deletes them on each signed-in phone and waits for its upload queue to drain, then deletes them on the server through phone B as a backstop, then closes the phones as before (each step in `finally`, so a failed step still runs the next).

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Compiles, style and smells clean | `:app:compileDebugAndroidTestKotlin :app:ktlintCheck :app:detektTest` | no errors | no errors | STATIC | PASS |
| The tests still pass and clean up | the sync-e2e job on a CI run started on this branch | all green | see the PR | EXTERNAL | see PR |
| A failed test leaves nothing | force a failure and check the family | no leftover | not run: it needs the live test accounts' passwords, which stay in CI secrets | EXTERNAL | NOT_ASSESSED |

## Outstanding / next steps

- Manual QA moves to the new QA login once Alexandros has signed in on the emulator and named the parent and baby.
