# Report: changes lost when the app is left during an upload

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-qp9y1m`; report 2026-12-23 saved photos |

## Task

A parent added a folder of saved photos on a real phone. The app said 56 were added; afterwards four of them were gone.
Find out why, and stop it.

## Context

The app shows a change at once and queues it for upload. A change the server refuses for good is dropped and undone on
the phone; a temporary failure is retried (sync design, "Writing", step 5, which counts an expired token as temporary).

What happened, from the live server's log and the libraries' code:

1. The phone uploaded 52 photo records, one by one.
2. The next eight requests, two for each of the four missing photos, got HTTP 401 with database code 42501
   ("permission denied"). The 52 before them had been accepted.
3. When the app goes to the background, the auth library (3.9.0) sets the session back to "initializing" until the app
   returns. Requests made then carry no session, so the server treats them as coming from nobody.
4. The app looked only at the code. 42501 also means "a signed-in member may not do this", which is final, so it
   dropped the four changes.

This is not only about photos. Every synced table refuses requests without a session in the same way, so an entry
logged just before leaving the app could be lost too.

That the app went to the background at that second is an inference: it is the one place found where the library drops a
valid session by itself, and the phone sent nothing to the server for at least the next minute.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to tell the two refusals apart | the code; the code and the HTTP status | both: 401 is temporary, whatever the code | The server answers 401 only when a request has no valid session, and 403 to a signed-in member | Agent |
| Turn off the library's background handling | yes; no | no | It also stops and restarts the session's renewal; the 401 rule is needed anyway for a session that ends mid-upload | Agent |
| Check for a session before each upload | yes; no | no | The session can go between the check and the request, so it would not replace the rule | Agent |

## What was done

- `sync/UploadFailure.kt`: a refusal with HTTP 401 is temporary.
- `sync/backend/ReportingUploader.kt`: passes the status on, for single changes and for imports.
- `ReportingUploaderTest`: the real uploader against a small local server that refuses.
- C4 in `docs/assurance/assessment-plan.md`.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A new row, an edit, a delete and an import sent without a session stay queued, and nothing is reported as refused | `ReportingUploaderTest`, failing before the fix | temporary, as an expired token is | as expected | ISOLATED | PASS |
| A change a signed-in member may not make is still dropped and reported | same | permanent | as expected | ISOLATED | PASS |
| Only the four photos were lost this way in the 24 hours before | live server log, all answers with 401 | none is lost | eight requests, all for those photos | DEPLOYED | PASS |
| Leaving the app during an upload loses nothing on a phone | by hand: add many photos, leave at once, come back | all are there | not run | DEPLOYED | NOT_ASSESSED |

Every suite of `scripts/local-ci.sh` passed in a cloud container except the backup scripts' test: the container's `age`
is older than the 1.3 it needs. This change does not touch the backup, and GitHub's CI runs that test. The emulator and
two-phone tests cannot run in the container.

## Outstanding / next steps

- The human partner: try it once on a phone with the next test build, as in the last row above.
- Photos already lost this way come back by choosing the same folder again. A lost entry has to be logged again.
- Not changed: every photo's record is first refused with 403 and then sent again as a plain insert, because a photo
  may not be updated. It works, but costs a second request per photo.

## References

- `docs/superpowers/specs/2026-12-18-sync-design.md`, "Writing", step 5.

## Change log

- 2026-12-25: created.
