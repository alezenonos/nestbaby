# Report: allergies and care on Today, and "Cream applied"

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-3f02dr`; report 2026-12-25 health profile; migration `20261225181000_cream_entries.sql` |

## Task

The second half of the baby's health profile: a carer sees the allergies and the current conditions a parent
shares, and can put the right cream on at the right time and say so with one tap (design picked by Alexandros on
2026-12-25).

## Context

The profile (report 2026-12-25 health profile) reaches a guest's phone already filtered by the server. Nothing
showed it there, and a cream had no kind of entry: it would have been logged as a medicine with a made-up dose.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How a cream is logged | A medicine; a new kind | A new kind with a name only | A cream has no dose, and guests see the log, so the entry never says what it is for | Agent |
| No allergy on a guest's phone | "No allergies"; nothing; ask | "Nothing shared here. Ask the parents." | The parents may not have written it down, or may keep it to themselves | Agent, unconfirmed |
| What parents see on Today | Nothing; everything; the cream cards | The cards of conditions with a cream | They know the allergies; the cream is a chore they share | Agent, unconfirmed |
| Slips on the button | Ask first; Undo; nothing | Undo for a few seconds, and the button rests for a minute | One tap for tired hands, and no double entry | Agent |
| How fresh the card is | Not said; last sync | "Up to date at 11:42" | A phone that was offline may not know the latest | Agent |
| Which cream a card counts | Any; the same name | The same name, however capitalised | Two conditions may need two creams | Agent |

## What was done

- Server: `cream` is allowed as a kind of entry.
- `Entry.Cream`, saved, copied, brought back, edited and deleted like every other kind.
- `logbook/Care.kt` (what Today and the forms say) and `ui/CareCards.kt` (the cards, the allergy line, the form
  that edits a cream). The save and its Undo are the quick buttons' own.
- `SolidsScreen` and `MedicineScreen` take what the app shows (`Shown`) instead of the log alone, for the allergies.
- Privacy policy: creams are part of the log and stay visible to guests.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A parent and a guest can log a cream | `supabase/tests/run.sh` (`sync_proof_schema.test.sql`, `guest_accounts.test.sql`) | Accepted | Accepted | INTEGRATED | PASS |
| What Today and the forms say, and which cream counts | `CareTest` | The design's rules | As expected | ISOLATED | PASS |
| A cream is stored by its name only, and is copied and changed like other entries | `EntryRowsTest`, `EntryTest`, `FamilyCopyTest` | Name only | As expected | ISOLATED | PASS |
| Lint, unit tests, coverage, screenshots, build, mutation strength, schema tests | `scripts/local-ci.sh`, on both changes over main at c6ab1e4 | Green, at least 90% | Green; the solids form's reference picture was recorded again, as main changed the form | ISOLATED | PASS |
| The button, Undo and the message's place on a real phone | | One entry; Undo removes it | Not run | DEPLOYED | NOT_ASSESSED |
| Emulator tests | They compile | Green | Not run: no emulator here | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- The new kind must be on the server before a phone with this version logs a cream: the server refuses it otherwise.
- A phone on an older version does not show creams until it updates; nothing is lost.
- Allergies and conditions are read by hand: the app does not check foods or medicines against them.
- Undo and the card on a real guest's phone have not been tried on a device.

## References

- Report 2026-12-25 health profile.

## Change log

- 2026-12-25: created.
