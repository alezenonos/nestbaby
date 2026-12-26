# nestbaby product scope and architecture principles

| | |
|---|---|
| Created | 2026-12-18 |
| Last edited | 2026-12-21 |
| Status | Scope confirmed by the human partner on 2026-12-18; open questions listed at the end |

## Purpose

Say what nestbaby does in its first release, what comes later and what it will not do, and set the
architecture principles every feature follows. It deliberately names no products, vendors or
technologies: those choices are made in their own design documents.

## Who it is for

Mothers and fathers of one baby. Each parent logs on their own phone, and both see the same baby's
records.

## Priorities

1. Feeding
2. Nappies
3. Health

Milestones and memories are the feature that sets nestbaby apart.

## Scope

### First release

| Area | What it covers |
|---|---|
| Feeding | Bottle (amount; formula or expressed milk), breastfeeding (side and duration), solids (the food, with an optional rough size or weight in grams, and how each food went down). A milk feed is either timed live with a start and stop timer or entered by hand afterwards |
| Nappies | Wet, dirty, both or dry; a rash flag; an optional note; for a dirty one an optional texture and colour |
| Health | Medicine (name, dose and unit, time given), temperature (value and unit) and vaccines (which vaccine, date given) |
| Milestones and memories | Free-form entries: the parent writes what happened (a first smile, a first word, any family moment), when, and an optional note. No built-in checklist |
| Family | An individual account per parent; inviting the second parent; one baby profile; a shared timeline showing who logged each entry |
| Offline use | Every entry can be logged without a connection and syncs later |
| Overview | A timeline of all entries and a summary of today |

Entries are logged by hand: the parent picks the type, fills in a short form and saves. Feeds can
also be timed live.

### Language, units and formats

- English only.
- Metric units only: amounts in millilitres, weights in grams and kilograms, lengths in
  centimetres, temperature in degrees Celsius.
- European conventions: day-month-year dates, 24-hour times, weeks starting on Monday.
- European data protection rules apply to every record, including where data is stored (see
  architecture principle 11).

### Next, in this order

Feed and nappy reminders, and a "forgot to log?" reminder after a long gap, were in this list and
are now built (each parent sets their own on their own phone).

These follow the first release for the first family, in the order set out in
`2026-12-18-app-blueprint.md`.

- Bringing in history from another app's export file.
- Photos on memories, including photos saved from the other app.
- Growth: weight, length and head size with a line over time, then percentile curves (see
  `2026-12-21-growth-design.md`).
- Saving a copy of the family's data to a place the parent picks, readable in a spreadsheet and by
  the importer.

### Later

- More than one baby per family, chosen from settings. The data model supports it from the first
  release; the picker comes later.
- Other carers, such as grandparents or a nanny, with roles.
- Logging sleep, and pumping. The night plan is built (see `2026-12-25-night-plan-design.md`): it helps parents
  settle the baby at night, and does not record sleep.
- Reminders for the next medicine dose.
- Trends and charts.
- An automatic regular copy of the family's data to the parent's own cloud drive.
- Signing in with an account from an outside provider.
- Combined feeds (breast and bottle in one entry).
- A paid family plan, with referrals and vouchers that can make it free (see
  `2026-12-18-family-plan-referrals-vouchers-design.md`). Logging and sync stay free.

### Out of scope

- Tracking the parent's own health, pregnancy tracking, routines.
- A built-in milestone checklist or developmental guidance.
- Other languages, and imperial units.
- Paywalls on logging or sync, articles and guides, year-in-review stories.
- Marketing messaging and install-attribution tools; analytics that start without consent.
- Smartwatch and lock-screen companions.
- Any in-app way to sign in as another user.

## Product principles

- **Fast entry.** The common case of each tracker takes a few taps. Detail fields are optional.
- **Records, not advice.** Health entries are what a parent recorded, not a diagnosis. The app gives
  no medical advice. One exception, decided by the owner on 2026-12-26: the night plan offers ready-made plans that
  follow named published guidance for the baby's age. The app says no health professional has checked them.
- **Memories, not tests.** Milestones are the family's own record of moments. The app never judges
  whether a baby is on track.
- **Attribution.** Every entry shows which parent logged it.

## Architecture principles

1. **Separate identities, shared family space.** Each parent is an individual account. A child
   belongs to a family space, and every record belongs to a child. Accounts are never shared. A
   family has one baby in the first release, but records are keyed by child so more can be added.
2. **Access is enforced by the server.** Only members of a family can read or write its children's
   records. Hiding data in the app is not access control. The rules that enforce this are covered by
   automated tests.
3. **Invitations are explicit.** An invitation is short-lived, single-use and can be withdrawn. A
   member can be removed; a removed member loses access to the family's data, including copies cached
   on their device.
4. **Local first, then sync.** Entries are written to an on-device store first, so logging is
   instant and works offline. A queue of pending changes syncs in the background and retries with
   backoff.
5. **Defined conflict and delete behaviour.** Each record carries a version; concurrent edits are
   resolved by a documented rule, and deletions are kept as markers until every device has synced
   them.
6. **Two kinds of time.** Each record keeps when the event happened, set by the parent, separately
   from when it was created and last changed. Times are stored with their time zone.
7. **Private data stays private on the device.** Child data is excluded from platform backups and
   device transfers. Logs never contain record contents.
8. **Encryption.** All traffic is encrypted in transit. If photos are added, they are encrypted
   before upload, and their keys are protected by the device's hardware-backed key storage rather
   than kept in plain form.
9. **Consent before analytics.** Nothing that reports usage or crashes runs until the parent opts in.
10. **Export and deletion.** A parent can export their family's data and delete their account; what
    happens to shared records when one parent leaves is decided before accounts ship.
11. **Data stays in the European Union.** Records, backups and sign-in data are stored and processed
    in the EU, under European data protection rules.

## Open questions

None. Sign-in starts with email and password; signing in with an account from an outside provider
comes later.

Backend, sync and the live timer's behaviour are settled in `2026-12-18-sync-design.md`.
The build order, journeys and screen map are in `2026-12-18-app-blueprint.md`.

## Change log

- 2026-12-18: created.
- 2026-12-18: scope confirmed: health covers medicine, temperature and vaccines; milestones are
  free-form memories; one baby and no carers at first; live timer and manual entry for feeds;
  English only; metric units and European conventions; EU data location.
- 2026-12-18: backend, sync and live-timer questions moved to the sync design.
- 2026-12-18: feed and nappy reminders, import from another app and photos on memories moved from
  "Later" to "Next, in this order"; pointer to the app blueprint added.
- 2026-12-18: sign-in settled (email and password first, outside providers later); dark theme added
  to "Later".
- 2026-12-19: data export moved from "Later" to "Next" (after import); an automatic copy to the
  parent's cloud drive added to "Later".
- 2026-12-19: reminders moved out of "Next" now that they are built.
- 2026-12-21: growth moved from "Later" to "Next".
- 2026-12-21: solids need only the food (rough size and grams optional); nappy texture and colour moved
  from "Later" into the first release. Logging must take very little time and never ask a parent to measure.
- 2026-12-25: the dark theme built, following the phone until a parent picks otherwise.
- 2026-12-25: each food of a meal can say how it went down and whether the baby had a reaction, in the
  parent's own words. The app gives no advice about it.
- 2026-12-25: a night plan the parents share, asked for by the owner. Logging sleep stays in "Later".
- 2026-12-26: ready-made night plans by age, an exception to "records, not advice".
