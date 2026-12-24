# Report: Private crash reports and usage summaries

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Pull request 116, branch `claude/project-thread-up9vt9` |

## Task

Alexandros: "Can we have logging and a way to get analytics? (Free is preferable)", then "Yes, design
stage 2", then approved the one-page design as drawn. Goal: know when the app breaks and which parts go
unused, for free, without anything a parent logs leaving the phone.

## Context

The app reported nothing, and its privacy policy says so. It holds health information about a baby.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What is sent | Each action as it happens; a weekly rough total | Weekly total | A "feed saved" event with its time rebuilds the baby's log elsewhere | Alexandros, approving the design |
| When | On by default; asked at sign-up; asked after a week | A card on Today after a week, off until a yes, guests never asked | A parent can judge it only after using the app, and may say no | Alexandros, approving the design |
| How it is sent | The service's phone library, filtered; our own small sender; our own database | Our own sender | The library contacts its server at start even when opted out, and adds the network name, time zone and error wording. Not including it is easier to prove than filtering it. This differs from "filtered library" on the approved page; what is sent does not | Agent |
| Turning it on | With this change; with a key later | A key later | The policy, the store form and the data agreement must come first | Agent |
| Leaving or being removed from the family | Keep reporting; forget | Forget, as at sign-out | The switches are on a screen that person can no longer reach | Agent, from the code review |
| Naming the service in a document | Keep documents free of names; name it in the runbook | Named in the runbook only | Its steps cannot be followed otherwise | Agent |

## What was done

- `reports/`: the week's rough counts, the two reports and nothing beyond their listed fields, a queue of
  at most 20 of each kind, the sender, and `Reports`, which holds the parent's choice.
- `ui/reports/`: the card on Today, the screen with both switches, the full lists and the last reports sent, and the
  Family tab's line.
- Wiring: crashes, failures the app already caught, changes the server refused, entries and memories
  saved, forms left unsaved, and import, copy and invites opened.
- An optional reports key in the build and the release workflow.
- [Runbook](../runbooks/turn-on-reports.md): account, exact policy text, store form answers, live check.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Nothing is counted, kept or sent before a yes, for a guest, or after sign-out | `ReportsTest` | Empty queue and store | As expected | ISOLATED | PASS |
| Reports hold only the listed fields and never an error's wording | `ReportJsonTest` | The design's table | As expected | ISOLATED | PASS |
| Reports wait without a connection and go oldest first; one the service refuses is dropped | `ReportSenderTest`, against a local server for the request | The design's rules | As expected | ISOLATED | PASS |
| A parent who signs out and in again, or switches on after a failure, is still served | `CountedTest`, `ReportsTest` | Counted and reported again | As expected | ISOLATED | PASS |
| The six new screens look as designed; no existing screen changed | Screenshot tests, and looking at each | The approved page | As expected | ISOLATED | PASS |
| Style, Lint, all unit tests, coverage, screenshots and build | `./gradlew ciQuick`, in a Linux container | Green | Green | ISOLATED | PASS |
| Tests catch small code changes | `./gradlew :app:pitestDebug` | At least 90% test strength | 90% | ISOLATED | PASS |
| The app still works on an emulator, and two phones still sync with the real backend | CI, started by hand on commit 290380e, without a reports key | Green | Green | INTEGRATED | PASS |
| The service accepts the reports and stores no address or place | None: there is no account yet | As the design's table | Not run | None | NOT_ASSESSED |
| A crash on a real phone is reported at the next opening | None | One crash report | Not run | None | NOT_ASSESSED |
| Tapping through the card and switches on a phone | None beyond screenshots | As designed | Not run | None | NOT_ASSESSED |

The first tests of `reports/` were written together with the code, not before it. The tests for the nine
faults found later (three while wiring, six in the code review) were written first and seen to fail, except
closing the reports screen at sign-out and forgetting on removal, which live in untested wiring.

## Outstanding / next steps

- An entry the phone's own database refuses is still counted as saved. Left as it is: the summary is rough, and
  the failure is reported on its own.
- Owner: follow the runbook before other families join the closed test.
- The store's console, not this, shows native crashes and freezes.
- Not found: whether the free plan keeps crash reports for a year, as it does events, and what it does
  past its limit.

## References

- [Design](../superpowers/specs/2026-12-23-private-reports-design.md),
  [plan](../superpowers/plans/2026-12-23-private-reports.md)

## Change log

- 2026-12-23: created.
