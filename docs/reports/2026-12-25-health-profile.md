# Report: the baby's health profile, allergies and conditions

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | Branch `claude/project-thread-3f02dr`; migration `20261225180000_health_profile.sql` |

## Task

"A place for allergies, medical conditions or issues" (2026-12-21), with guests seeing allergies by default and
parents choosing whether to share a condition. On 2026-12-25 Alexandros picked the design with a care note and a
one-tap "Cream applied". This is its first half: the profile itself. The second half shows it to guests on Today,
puts allergies on the solids and medicine forms, and adds "Cream applied".

## Context

Nothing in the app held an allergy or a condition. The sync filter sends a guest the baby's whole row, so a
private condition cannot be a field of the baby: it needs a table whose rows are filtered one by one.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How much to help a carer | List only; care note with one-tap cream; reminders too | Care note with one-tap cream | Helps without more alarms | Human |
| Who sees an allergy | Parents only; guests by default | Guests by default, one switch for all of them | A carer needs to know | Human (default), agent (one switch) |
| Who sees a condition | Always shared; asked each time | Private until shared, one by one | Some are personal | Human (choice), agent (private at first) |
| Sharing per guest | Each guest; all guests together | All together | Simple default; per guest can come later | Agent, unconfirmed |
| A condition that got better | Delete; keep | "Better now" keeps it for parents and takes it off guests' phones | History helps parents, not a carer | Agent, unconfirmed |
| Where the rule is enforced | App only; server | The table's access rules and the sync filter, compared by a test | A guest's phone must never hold a private row | Agent |
| Row the app cannot read | Show it anyway; leave it out | Left out of the list; counted when a copy is read | An unreadable end date must not turn a past condition into a current one | Agent |
| One allergy hidden among shared ones | Show the switch as on; as off | Off, with "Guests see 1 of 2" | A parent must not think a carer knows about a hidden allergy | Agent, after review |
| Medical advice | Check food and medicine against allergies; never | Never | The app cannot do it safely | Agent, unconfirmed |

## What was done

- Server: table `health_item` with its access rules, record times, deletes that win over late edits, and the
  same limits as the forms. Deleting a family "made by mistake" is refused while its profile holds anything.
- Sync filter: parents get every row, guests only the shared ones that have not ended.
- App: `logbook/HealthItem.kt`, `HealthRow.kt` and `HealthProfile.kt` (what an item is, how it is stored, what
  changes), `sync/backend/PowerSyncHealthTable.kt`, and the screens in `ui/family/HealthScreens.kt`, opened
  from the Family tab by parents only.
- Save a copy: `health.csv` in the file, brought back like entries and memories. A copy made before this still
  reads.
- Privacy policy: the profile under "What we keep", and what guests see of it.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| C2: a guest reads only what is shared and current, and changes nothing; another family reaches nothing | `supabase/tests/run.sh` (`health_profile.test.sql`) | The design's rules | All passed | INTEGRATED | PASS |
| C2: the sync filter hands each user exactly those rows | `sync_parity.py`, run by the same script; taking the "has not ended" rule out made it fail | Same rows as the access rules | Same rows | INTEGRATED | PASS |
| C4: a family holding a profile item is not deleted as empty | `delete_family.test.sql`, `FamilyViewTest` | Refused | Refused | INTEGRATED | PASS |
| C5: a copy brings the profile back into the importing parent's family only | `SavedCopyTest` | The file's ids ignored | As expected | ISOLATED | PASS |
| Lint, unit tests, coverage, screenshots, build, schema tests | `scripts/local-ci.sh`, on this change over main at c6ab1e4 | Green | Green; Lint, unit and backup tests on a second run, after a download and an old tool failed the first | ISOLATED | PASS |
| Mutation strength at least 90% | `:app:pitestDebug`, in the same run | 90% | Passed | ISOLATED | PASS |
| The live sync service takes the new filter | | Accepted | Not run | DEPLOYED | NOT_ASSESSED |
| On a real phone, and between two phones | | Parent adds, guest sees or does not | Not run | DEPLOYED | NOT_ASSESSED |
| Emulator tests | | Green | Not run: no emulator here | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- Order on release: the server change first, then the sync filter, then the app. A phone with the app but without the
  table on the server cannot upload anything until the table is there. Both need Alexandros's go-ahead.
- Must ship in the same app version as the second half: until then a guest's phone has the shared rows but does not
  show them, so the "Guests see" switches would promise too much.
- The policy's "Last updated" date and `POLICY_VERSION` change together on the day this ships.
- Google Play's health form: "Diseases and Conditions Management" needs adding.
- The baby born early (curves from the due date) follows in [its own report](2026-12-25-born-early.md).

## References

- Design guides in `docs/design/`; guest accounts design `docs/superpowers/specs/2026-12-20-guest-accounts-design.md`.

## Change log

- 2026-12-25: created.
