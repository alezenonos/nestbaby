# Report: the privacy policy covers photos

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`, PR 99, 100, 108, 109, 110 (photos), PR 89 (the policy) |

## Task

The photo design asks for the policy pages and their version to change before a release has photos.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to say about the key | that photos are encrypted; also that we could open them | both | The server keeps the key, so "encrypted" alone would mislead | Human (the key, 2026-12-22); Agent (the wording) |
| The version | the same day as the last one; the next day | 24 December 2026 | Two different texts must not carry one version | Agent |
| The terms | leave; add photos | photos stay the parent's, and only ones they may share | The terms spoke only of what a parent writes | Agent |

## What was done

- The three pages in `docs/legal/`: what is kept, who can see it, where it is stored, how long, and copies.
- `POLICY_VERSION`, kept with each new account. The blueprint marks photos as built.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A new account keeps the new version | `AccountFlowTest` | 2026-12-24 | as expected | ISOLATED | PASS |
| Only parents see photos; the place is not kept; what the backup removes and when | read against the photo rules, `PhonePictures`, `supabase/backup/photos.sh` | the text says what they do | as expected | STATIC | PASS |
| Deleted photos leave the live store and the backup | the nightly run on the live service | as the policy says | not run yet with photos | DEPLOYED | NOT_ASSESSED |
| The text meets the law | a lawyer | | not read by one | EXTERNAL | NOT_ASSESSED |

## Outstanding / next steps

- The nightly run needs the photo store's settings before the deletion times in the policy are true.
- Accounts made before this version agreed to the earlier text. They are to be told before photos reach them.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`.

## Change log

- 2026-12-23: created.
