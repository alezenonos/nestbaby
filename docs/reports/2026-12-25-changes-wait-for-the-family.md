# Report: A change made just before the family is known is kept

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude Opus 5.5 (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (PR open, waiting for review) |
| Related | branch claude/project-thread-ht173e (with the update test) |

## Task

The owner does not want to lose any data. While building the update test, the test's first
entry was silently dropped: the app's stores ignore a change until they know the signed-in
family. The question was whether a parent could hit the same thing, for example by logging with
a quick button straight after signing in, joining or reopening the app.

## Context

`FamilyWrites` (used by the entry and memory stores, the growth curves, the festive touches and
the baby correction) learns the family from its own listener on the phone's database. The tabs,
and so the + button and quick buttons, appear once the screens' own listener on the same data
says the family is known. The two listeners can be a moment apart. A change made in that moment
had no family and was dropped with no message. A person is very unlikely to be that fast (the
quick buttons still need two taps), but the loss would be silent.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Fix or leave | Leave (screens make it unlikely); fix | Fix before the first release | No silent data loss; quick buttons shorten the margin | Coordinator for the owner, agent agreed |
| How long to wait | No limit; a short wait; wait for sign-in | 2 seconds, then drop as before | The listeners differ by milliseconds; a short wait cannot hand a change made while signed out to whoever signs in next, since signing in takes longer | Agent (unconfirmed with the owner) |
| Where | Each store; `FamilyWrites` | `FamilyWrites` | One place covers entries, memories and the rest | Agent |

## What was done

- `logbook/FamilyWrites.kt`: a change made with no family known is queued and waits up to 2 s
  for the family, then is saved in it; changes keep their order. The existing rules stay: a
  change made in one family is not saved after moving to another, and one made with nobody
  signed in for longer than the wait is ignored.
- `logbook/FamilyWritesTest.kt`: six tests (saved when the family arrives, order kept, several waiting changes all dropped once the wait has passed (each wait starts when its change is made; Codex review), dropped
  after the wait, saved just within the wait, not saved after moving family).
- KDoc of `DatabaseEntryStore` updated.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| New tests failed before the fix | `:app:testDebugUnitTest --tests '*FamilyWritesTest*'` | 3 of 5 fail | 3 failed (the waiting cases) | ISOLATED | PASS |
| All unit tests pass with the fix | `:app:testDebugUnitTest` | all pass | 1156 passed after the review fix; 1188 after merging main | ISOLATED | PASS |
| Style, smells, lint, coverage | `ktlintCheck detekt :app:lintDebug :app:koverVerify` | clean | exit 0 | STATIC/ISOLATED | PASS |
| Quick buttons go through the fixed path | read `ui/QuickLog.kt` (`store.add`) | uses `EntryStore.add` | `DatabaseEntryStore.add` → `FamilyWrites.write` | STATIC | PASS |
| Mutation strength | `:app:pitestDebug` in Release run 51833796926 (fb44073) | ≥ 90% | job passed, before main was merged in | ISOLATED | PASS |
| On a phone or emulator | — | — | not tried; the race is too short to reproduce by hand | — | NOT_ASSESSED |

## Outstanding / next steps

- The 2-second wait is the agent's call; the owner may set another.
- Merge after PRs 147 and 148 and before the next full test build.
