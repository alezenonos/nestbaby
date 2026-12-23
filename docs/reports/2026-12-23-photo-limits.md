# Report: limits on photos

| | |
|---|---|
| Date created | 2026-12-23 |
| Last edited | 2026-12-23 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-xn3qn6`; the pass-through reports of the same day |

## Task

"Photo limit could be 50MB as well. Photos per memory should only allow up to three. Ideally one."

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Photos per memory | five; three; one | three, the first one large | Three allowed, one is the idea | Human (2026-12-23) |
| Files of one family on the server at once | no limit; 100 MB; 50 MB | 50 MB | The free plan holds 1 GB for everyone | Human (2026-12-23) |
| Where the limits are held | the app; the server | the server, and the app for three | An app that was tampered with could pass its own limit | Agent |
| A photo over three, when both parents add at once | keep it; drop it silently; refuse it and say so | refuse and say so | Nothing disappears without a word, and the picture is still where it was picked | Agent |
| A file over 50 MB | refuse for good; wait on the phone | wait | Room comes by itself as photos are delivered | Agent |
| Which photo is the main one | the parent chooses; the first | the first | Nothing new to learn or to store | Agent |

## What was done

- Migration `20261223210000_photo_limits.sql`: `prepare_photo` refuses a fourth photo; the store's upload rule asks
  `has_photo_room`.
- App: the limit of three, the message about a refused photo, the main photo large on the memory's page and form. When
  a parent swaps a photo, the old one is removed before the new one is added.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A fourth photo is refused, a photo sent twice is not, and a removed one makes room | `supabase/tests/photo_limits.test.sql` (failed before the migration) | as decided | as expected | ISOLATED | PASS |
| At 50 MB no file is accepted from either parent, other families are not affected, and room returns | same | as decided | as expected | ISOLATED | PASS |
| A refused file waits on the phone and goes up later; a refused photo is told to the parent | `FamilyPhotosTest`, `RefusalsTest` | as decided | as expected | ISOLATED | PASS |
| The main photo is large, the others small | screenshot tests, looked at | as decided | as expected | ISOLATED | PASS |
| Two phones adding a third and a fourth photo at the same moment | by hand: two database connections, the first held open for three seconds | the second waits and is refused | as expected, three photos | ISOLATED | PASS |
| The limits on the live backend | after the owner applies the migration | as decided | not run yet | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- Decided for later: 500 entries per family per day, imports apart, and a warning at 700 MB of stored files.
- The last file that fits may take a family up to 3 MB over 50 MB.

## References

- Design `docs/superpowers/specs/2026-12-23-photos-on-memories-design.md`, Limits.

## Change log

- 2026-12-23: created.
