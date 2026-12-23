# Report: the photo backup is postponed

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`, PR 100 (the photo backup), PR 112 (the policy) |

## Task

"Can we postpone the photo backup for now? Maybe parents don't want their photos backed up in our systems."

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Back up photo files | now; later | later | Parents may not want it | Human (2026-12-23) |
| How to switch it off | remove the code; a setting the owner adds; off unless the workflow says on | off unless the workflow says on | Nothing to set up, and the tested code stays for when it returns | Agent |
| The clean-up of deleted photos | off as well; stays | stays | The policy promises it, and it needs no backup | Agent |
| A run without the photo store's settings | fail; warn | warn | The database backup is complete by then, and a failure every night would hide a real one | Agent |
| Version of the policy | a new date; keep 24 December 2026 | keep | No account has agreed to that version yet | Agent |

## What was done

- `supabase/backup/photos.sh`: copies only with `PHOTOS_COPIES=on`; without it, only the clean-up runs.
- The policy, the delete-account page, the runbook, the design and the assessment plan say that photos are not backed up.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Nothing of a photo goes to the backup, and a deleted photo's file leaves the store | `supabase/backup/photos.test.sh` (failed before the change) | no copy; only that file removed | as expected | ISOLATED | PASS |
| Without the photo store's settings the run succeeds and warns | same | warning, nothing deleted | as expected | ISOLATED | PASS |
| Lost photo records still delete nothing | same | the run fails, files stay | as expected | ISOLATED | PASS |
| With copying on, everything works as before | same, the earlier checks | unchanged | as expected | ISOLATED | PASS |
| No account agreed to the earlier text of this version | count on the live database | 0 | 0 | DEPLOYED | PASS |
| The clean-up runs on the live store | the nightly run | deleted photos' files go | cannot run: the store's settings are missing | DEPLOYED | BLOCKED |

## Outstanding / next steps

- Before a release with photos, the four `PHOTOS_S3_` secrets are still needed, for the clean-up. Until then the
  files of deleted photos stay in the store, encrypted and unreadable to phones.
- If the backup returns, it may be a choice for each family.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`.

## Change log

- 2026-12-23: created.
