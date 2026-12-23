# Report: photos only pass through the server, server part

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`, PR 113 (the photo backup postponed) |

## Task

"We don't really want to keep private information in the form of a photo of babies. The minimum possible the
better. So we might just keep it in storage for syncing purposes. What is the minimum conceptual change to do that
wouldn't require re-architecting it?"

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What the server keeps of a photo | its files; its files until both parents have it; nothing at all | until both parents have it | The least we can hold without both apps being open at the same time | Human (2026-12-23) |
| Who says a photo arrived | the server, from its download log; the phone | the phone | A download can break off half way; only the phone knows it can open the file | Agent |
| What "both parents" means | two confirmations; every active parent of the family | every active parent | A parent who joins or leaves changes who must have it | Agent |
| Who removes the files | the nightly job outside the backend; an hourly function inside it | inside | Sooner, and no key of the photo store leaves the backend | Agent |
| How the function knows its caller | a key the owner copies; a random token the database makes | the database's token | Nothing for the owner to set up or lose | Agent |
| The nightly job's photo step | remove; keep as a check | a check that only reads | Nobody would see the hourly clean-up fail | Agent |
| The script that copied photos to the backup | keep, switched off; remove | remove | Files that leave within the hour cannot be backed up at night | Agent |

## What was done

- Migration `20261223200000_photo_handover.sql`: `photo_received`, `photo.delivered_at`, the list of files to remove, the
  hourly start. Files of a photo that was handed over can be neither read nor uploaded again.
- `supabase/functions/clear-photos`: removes those files through the photo store.
- `supabase/backup/check-photos.sh` replaces `photos.sh` in the nightly run, which no longer needs the photo
  store's settings.
- Runbook, design, assessment plan and README.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A file leaves only when every active parent confirmed, or when its photo was deleted | `supabase/tests/run.sh`, checks labelled C4 in `photo_handover.test.sql` (failed before the migration) | nothing leaves early | as expected | ISOLATED | PASS |
| Guests, other families and other people's names cannot confirm; phones cannot run the clean-up | same, checks labelled C2 | refused or ignored | as expected | ISOLATED | PASS |
| What each phone syncs still matches the access rules, with the new column | `sync_parity.py`, part of the same run | same rows | same rows | ISOLATED | PASS |
| The clean-up goes on until all is gone, and fails when the store removes nothing | `node --test supabase/functions/clear-photos/clear.test.mjs` | 5 tests pass | 5 passed | ISOLATED | PASS |
| The nightly check reports files that should have left, files without a record and lost keys | `supabase/backup/check-photos.test.sh` | reported, connection string hidden | as expected | ISOLATED | PASS |
| The schedule, the call and the function work on the live backend | after the owner applies the migration and agrees to the deployment | leftovers of deleted test photos go | not run yet | DEPLOYED | NOT_ASSESSED |
| The extensions `pg_cron` and `pg_net` behave like the tests' stand-ins | same | the function is called every hour | not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Live, before merging: apply the migration, deploy the function, put its address in the vault (runbook). The next
  nightly run would otherwise report the leftovers of deleted test photos.
- App part: fetch full photos in the background, confirm them, hold uploads while there is one parent, warn before a
  sign-out. Until then no phone confirms, so only deleted photos are removed.
- "Save a copy" must bring photos back to memories that are still in the log.
- The privacy policy still says "the next nightly clean-up"; it changes with the app part, before any release.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, Passing through.

## Change log

- 2026-12-23: created.
