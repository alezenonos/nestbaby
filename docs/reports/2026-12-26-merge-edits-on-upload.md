# Report: Keep both parents' corrections when phones upload

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #186 (NB01, the part between phones) |

## Task

Alexandros asked to check an outside audit of the app against the code, open issues for what is right, and fix them with
proof. This one: Fix the audit's first finding where two phones meet: an edit made without signal undoes the other parent's when it is uploaded.

## Context

PR for issue 185 keeps both corrections on one phone. A phone that was offline still sent the whole block of details when it came back, over what the server had by then.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where the two edits are put together | On the server; on the phone that uploads | On the phone | No change to the live database, and older versions of the app keep working | Agent |
| How the phone knows what it changed | Compare with what it shows now; keep what was there before each change | Keep what was there before | What it shows now may already hold the other parent's change | Agent |
| Two phones uploading at the same moment | Last one wins; write only if the entry is still as read, else read again | Write only if unchanged | Otherwise the loss would only become rarer | Agent |
| The server shows no such entry | Drop the edit; send it as before | Send it as before | A request without a session sees nothing either, and its change must stay queued | Agent |

## What was done

- The phone's database queues a change to an entry's details with what they were before (`sync/backend/LocalSchema.kt`). This changes the database on the phone only.
- `ReportingUploader` reads the entry on the server, puts in only what this phone changed, and writes it if nobody changed it in between; otherwise it reads again.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C4: an uploaded edit leaves what the other parent changed on the server | Unit tests with a stand-in for the server; they failed with the old upload put back | Both changes | Both changes | ISOLATED | PASS |
| C4: an edit that arrives in between is kept too | Same | Both changes | Both changes | ISOLATED | PASS |
| C4: an edit sent without a session stays queued | Same | Stays queued | Stays queued | ISOLATED | PASS |
| C4: two phones that edit apart both keep their change, on the real services | `C4_editsMadeOfflineToDifferentFieldsAreBothKept`, on GitHub | Both changes on both phones | See the PR | DEPLOYED | See the PR |
| An update from the version on the phone keeps everything, as the phone's database changes | Update check of the Release workflow | Nothing lost | Not run for this change alone | DEPLOYED | NOT_ASSESSED |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a device | Emulator tests on GitHub, on all the audit's fixes together | Green | See the PR | INTEGRATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- The time of an entry and its details are separate: two edits to the time still keep the later one.
- Run the Release workflow's update check on the build with all the audit's fixes before it is installed.
- Edits queued by the version before this one have no earlier value and are sent as before.

## Change log

- 2026-12-26: created.
