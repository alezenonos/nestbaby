# Report: the update check also covers a correction made offline

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude Opus 5.6 (Claude Code) |
| Human partner | Alexandros Zenonos |
| Status | In progress: waits for a run on GitHub |
| Related | Branch `claude/project-thread-ht173e`; #196 changes how corrections are queued and sent |

## Task

The owner does not want to lose data when updating. #196 changes the phone's local tables and the way a
correction is uploaded, so the release's update check has to cover a correction, not only a new entry.

## Context

The check made one entry online, then one offline, updated, and looked for both. A correction still waiting
in the previous version's queue was not covered. #196 queues each correction with what the entry held
before; one queued by an older version has no such record and must still be sent.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to cover it | A second test; the same test with one more change | The same test | One emulator run, one more change and no more entries in the shared test family | Agent |
| How many waiting changes to expect | Exactly two; at least two | At least two | The app may queue changes of its own, such as for photos | Agent |

## What was done

- `UpdateKeepsDataTest`: before the update, the entry already on the server is corrected offline from 90 to
  95 ml. After it, the phone must show 95, the change must still wait, and the server must then hold 95.
- The comment in `scripts/update-test.sh` says so.
- `scripts/update-test.sh`: a temporary folder it cannot delete no longer fails the check. In run 51997421549
  both halves passed ("The update kept everything."), then the clean-up failed because the emulator was still
  writing to its folder as it stopped, and the job went red.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The test builds in this version and in the one on the owner's phone (3cd3723) | `:app:compileDebugAndroidTestKotlin` in both | Builds | Builds in both | STATIC | PASS |
| Style and code smells | `:app:ktlintCheck :app:detektMain :app:detektTest` | Clean | Clean | STATIC | PASS |
| A correction waiting in 3cd3723 survives the update and reaches the server | The `update` job of a Release run | 95 ml on the phone and on the server | Both halves passed in run 51997421549 with #196 in; that run was red because of the clean-up, so a green one is awaited | DEPLOYED | NOT_ASSESSED |
| A passed check stays passed when the clean-up fails, and a failed one still fails | The script's own `finish`, run with a stand-in that keeps writing for 3 s | Exit 0 after a pass, 1 after a failure | Old script: 1 after a pass, 4 times of 4. New: 0, 4 of 4, and 1 after a failure | ISOLATED | PASS |

## Outstanding / next steps

- A green Release run with the clean-up fix.

## References

- `docs/reports/2026-12-25-update-keeps-data.md`

## Change log

- 2026-12-26: created.
