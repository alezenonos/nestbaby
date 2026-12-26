# Report: signing out counts the entries still being saved

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #137 |

## Task

Fix issue 137, one of the findings of the audit that can lose an entry. He asked for the open issues to be fixed before he installs a new version, each in its own pull request. It builds on
issue 136, which keeps what could not be saved.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: signing out counted the changes waiting to upload, but not one still on its way into the phone's
database, nor one the database refused, and then cleared the phone.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What signing out does about them | count at once; wait, then count | wait, then count | A save takes a moment, and only its end tells whether it will upload | Agent |
| Logging while the count runs | allow; cover the screens | cover them with "Signing out…" | Otherwise something logged after the count is lost with the phone's copy | Agent |
| Where the count lives | a parameter of each store; the scope they save on | the scope (`PhoneSaves`) | A new store is counted without anyone remembering to | Agent |

## What was done

- `logbook/PhoneSaves.kt`, `FamilyWrites.kt`: `settled` waits for the changes on their way, then says how many were not
  saved.
- `NestBabyApplication.kt`: what signing out, leaving and deleting count now includes them.
- `ui/AppRoot.kt`, `ui/NotSaved.kt`: "Signing out…" covers the screens while it runs.
- README: signing out counts unsaved changes.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The count waits for changes on their way and includes those not saved, over every store | `PhoneSavesTest` | as in issue 137 | as expected | ISOLATED | PASS |
| "Signing out…" shows and goes | by hand on a phone | covers, then the sign-in screen | not run | DEPLOYED | NOT_ASSESSED |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |

## Outstanding / next steps

- None.

## References

- <https://github.com/alezenonos/nestbaby/issues/137>

## Change log

- 2026-12-25: created.
