# Report: saved entries for the signed-in family

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete |
| Related | follows PR 30 (family screens) and PR 29 (saving entries); branch `claude/project-thread-m1ab4b` |

## Task

After the family screens merged, a signed-in parent in a family still saw sample entries. The goal:
the signed-in app shows and saves the family's real entries, in the phone's synced database.

## Context

`DatabaseEntryStore` (saving entries) and the family screens were built in parallel. The store needs
to know who is logging and into which family and baby (`LogContext`); the family screens already
read exactly that (`FamilyView`). `NestBabyApp` takes the store through its `logging` parameter and
falls back to sample entries without it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the store learns the family | A separate adapter class from `FamilyView`; `FamilyView` implements `LogContext` | `FamilyView` implements `LogContext` | It already holds the three ids and `nameOf`; no second class to keep in step, and a data class compares equal so the entries are not reloaded when the family is read again unchanged | Agent |
| Where the store lives | Built in the screen for each signed-in parent; one store for the app's lifetime that follows sign-in | One store in `NestBabyApplication` | It outlives rotation, and following sign-in means signing out empties it without a second code path | Agent |
| Offline session check | Follow the raw sign-in state; keep the last known signed-in parent | Keep the last known (`lastKnown`, as the screens do) | Otherwise a failed session refresh offline would empty the log while the tabs still show | Agent |
| Mutation score at the bar | Lower the threshold; restructure; strengthen a test | Strengthened one existing test of the sign-in screen that could not fail | Rule in `CLAUDE.md`: add an assertion rather than lower the bar | Agent |

| Refused-change message shown once | Collect the backend's flow directly; hand each message to one listener | `deliveredOnce` | Review finding: the backend replays its last 16 refusals to every new listener, so a rotation would show old messages again | Agent |
| Tabs before the family is on the phone | Show the tabs; wait on the loading screen | Wait (`landing(..., familyReady)`) | Review finding: with a membership but no readable family the store has nowhere to save, and an entry would vanish without a word | Agent |

## What was done

- `family/FamilyView.kt`: `FamilyView` implements `LogContext` (`authorId` is the signed-in parent).
- `family/LogContexts.kt`: `logContexts(auth, familyOf)` gives the signed-in parent's family, or null.
- `NestBabyApplication.kt`: builds the store over the synced database and the refused-change
  messages once, and hands the screens one `Flows`; `ui/Flows.kt` carries `logging`.
- `ui/AppRoot.kt`: the tabs get `logging`; `MainActivity.kt` reads `flows`.
- `account/AccountFlowTest.kt`: the malformed-email sign-in test now starts from a screen with no
  message, so it fails if the message is not shown.
- `sync/DeliveredOnce.kt`: hands each refused-change message to one listener only.
- `account/Landing.kt`: the tabs wait until the family and its baby are on the phone.
- `README.md`, `CLAUDE.md`: status brought in step.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Entries are logged by the signed-in parent into their family and baby; unknown ids read "Someone" | `LogContextsTest` (5 tests, seen failing to compile first) | ids of the signed-in parent's family; null when signed out or before the family arrives; kept when the session cannot be checked offline | 5 passed | ISOLATED | PASS |
| Style, code smells, Android Lint, unit tests, coverage, screenshots, debug build | `scripts/local-ci.sh` | all pass | all passed | ISOLATED | PASS |
| Mutation testing | `:app:pitestDebug` | test strength at least 90% | 90% | ISOLATED | PASS |
| A refused-change message reaches one screen once; the tabs wait for the family | `DeliveredOnceTest`, `LandingTest` (seen failing first) | shown once, not replayed; loading until the family is there | passed | ISOLATED | PASS |
| A parent's entry is saved and reaches the other parent's phone through the app's screens | none run here | entry appears on both phones | not run | INTEGRATED | NOT_ASSESSED |
| Emulator tests, schema tests, two-phone sync | GitHub run started by hand on the branch | pass | see the pull request | INTEGRATED | NOT_ASSESSED (locally) |

## Outstanding / next steps

- The whole journey on two real phones (create, invite, join, log, see it on the other phone) is the
  next pull request's test.
- Mutation testing sits exactly at the bar on `main`. Most survivors are in compiler-generated code
  around coroutines that no test can see; a few real ones remain in the entry summaries.
- A parent whose membership is no longer active now waits on the loading screen (with sign out)
  instead of seeing sample tabs. What a removed parent should see is still the owner's decision.
- A refused-change message not yet shown when a parent signs out is shown to the next parent who
  signs in on that phone.
- Review (`code-review`, low): two important findings, both fixed with a failing test first.

## References

- `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`
- `docs/reports/2026-12-19-family-screens.md`

## Change log

- 2026-12-19: created.
