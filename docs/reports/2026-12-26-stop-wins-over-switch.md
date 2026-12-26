# Report: A stop wins over a switch made offline

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress |
| Related | Issue #204, follows #188 |

## Task

One parent stops a feed while the other, without signal, switches breast. #188 kept the new side and asked the owner to
confirm. He decided that the stop wins.

## Context

Both changes are to the same feed, and the phone without signal cannot know of the stop. Its switch used to arrive later and leave a side running with nobody feeding.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| A stop on one phone, an offline switch on the other | Keep the new side; the stop wins | The stop wins | The feed is over | Alexandros |
| The new side was stopped too before the phone had signal | Drop it; keep it | Keep it | It is a finished feed with its own length, and an entry is never lost (C4) | Agent |
| The feed was deleted, not stopped | Drop the new side; keep it | Keep it, as before | The decision was about a stop, and a server that shows no row may only mean a request without a session | Agent |
| Telling a stop from this phone's own half-sent switch | Compare who changed it; compare the moment of the end | The moment | One parent may use two phones | Agent |

## What was done

- `SwitchedMeanwhile` no longer asks whether another side runs: if the other parent ended the feed, by a stop or a switch, the new side is left out and leaves this phone, unless it was stopped by then.
- An end at the very moment this phone recorded is its own, from an upload cut short, so the new side is still sent.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C4: a feed the other parent stopped is not left running by an offline switch | `ReportingUploaderTest`; failed before the change | New side not sent, gone from the phone | Same | ISOLATED | PASS |
| C4: a switch cut short halfway is still completed | `ReportingUploaderTest` | New side sent | New side sent | ISOLATED | PASS |
| C4: a new side already stopped is kept | `ReportingUploaderTest` | Sent | Sent | ISOLATED | PASS |
| C4: the same on two phones, on the real services | `C4_aFeedStoppedOnOnePhoneStaysStoppedWhenTheOtherSwitchedItOffline`, on GitHub | Stopped on both phones | See the PR | DEPLOYED | See the PR |
| Style, lint, unit tests, coverage, mutation and screenshots | `scripts/local-ci.sh` | No failure | See the table on the PR | STATIC, ISOLATED | See the PR |
| It works on a real phone | Not tried |  |  | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- If the feed really went on, the new side's start time is lost when it is dropped while still running; the parent starts it again. The app does not say that it was dropped.
- The other way round is unchanged: if the switch reaches the server first, because the phone that stops has no signal or stops a moment later without having seen the switch, the new side keeps running.
- If the phone without signal switched twice, the first new side is a finished feed and is kept, and the second still runs.
- If both parents end the feed in the same second, the new side is kept.

## Change log

- 2026-12-26: created.
- 2026-12-26: the two-phone test failed on GitHub because it did not wait for the stop to be queued, so the switch could reach the server first; it now holds the stop back until it is queued.
