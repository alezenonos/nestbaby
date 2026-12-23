# nestbaby local-first sync design

| | |
|---|---|
| Created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Status | Proposed |
| Builds on | `2026-12-18-product-scope.md`, architecture principles 1 to 7 and 11 |

## Purpose

Say how entries get from one parent's phone to the other's while logging always works offline. Like
the scope spec, it names no products, vendors or technologies; the chosen services are recorded
outside the repository.

## Goals

- Logging is instant and never waits for the network.
- A parent sees the other parent's entries within seconds when both are online, and as soon as they
  reconnect otherwise.
- Only members of a family can read or write its data, enforced by the server.
- All data and sign-in information stays in the EU.

## Non-goals

- More than one family per account, more than one baby, other carers (all later, per the scope).
- Live collaborative editing of the same entry. Two parents editing one entry is rare; a simple rule
  settles it.
- Push notifications.

## Components

| Component | Role |
|---|---|
| App | Holds a full copy of the family's data in an on-device database. Every read and write goes to that database. Pending writes go into an upload queue. |
| Sync client | Part of the app. Downloads changes for the family and drains the upload queue when online. |
| Sync service | Streams server-side changes to each device, filtered to the families that device's user belongs to. |
| Backend | Sign-in, the authoritative relational database with row-level access rules, and server functions for invitations and account deletion. |

All server components run in EU regions. A region is fixed when a service is created, so it is
chosen once, up front.

## Data model

| Table | Key fields |
|---|---|
| `family` | `id`, `created_at` |
| `family_member` | `family_id`, `user_id`, `role` (owner or parent), `status` (active or removed), `joined_at` |
| `invitation` | `id`, `family_id`, `code_hash`, `created_by`, `expires_at`, `used_by`, `used_at`, `revoked_at` |
| `child` | `id`, `family_id`, `name`, `birth_date`, `sex` (which growth curves to draw; empty until a parent picks) |
| `entry` | `id`, `family_id`, `child_id`, `type`, `occurred_at`, `ended_at`, `time_zone`, `details`, `author_id`, `created_at`, `updated_at` |
| `memory` | `id`, `family_id`, `child_id`, `title`, `occurred_on`, `note`, `author_id`, `created_at`, `updated_at` |

- **Identifiers are created on the phone** as random UUIDs, so an entry made offline has its final
  identity at once and can be uploaded more than once without creating duplicates.
- **`family_id` is on every row**, even where it follows from `child_id`, so access rules and the
  download filter are one simple condition.
- **`type` and `details`.** `type` is one of the first-release kinds (bottle, breastfeed, solids,
  nappy, medicine, temperature, vaccine). `details` holds the fields that belong to that kind, checked
  by the app and by the backend against a per-type schema.
- **Two kinds of time** (principle 6). `occurred_at` and `ended_at` are what the parent set; with
  `time_zone` they show the time as it was where the event happened. `created_at` and `updated_at`
  are set by the server.
- **Units are fixed** (millilitres, grams, degrees Celsius), so amounts are stored as plain numbers.

## Live feed timer

A running feed is an ordinary `entry` with `occurred_at` set and `ended_at` empty. Stopping the timer
sets `ended_at`. Because it is just data:

- it keeps "running" when the app is closed or the phone restarts;
- the other parent sees that a feed is in progress and can stop it;
- if the phone is offline, the start and stop sync later like any other change.

This settles the open question in the scope spec. A notification showing the running timer is a
later addition.

## How data moves

### Writing

1. The app writes the change to the on-device database inside one local transaction, which also adds
   it to the upload queue.
2. The screen updates immediately from the local database.
3. When online, the sync client sends queued changes to the backend in order. Each change is an
   upsert or delete by `id`, so sending it twice is harmless.
4. The backend checks the access rules and the per-type schema, then applies the change.
5. A change the backend rejects is undone on the phone. The sync client tells two kinds of failure
   apart:
   - **Temporary** (no connection, server unavailable, expired token): the change stays at the
     head of the queue and is retried with backoff.
   - **Permanent** (no longer a member, data that breaks a rule, a record that does not exist):
     retrying cannot help. The change is removed from the queue, the phone's copy of the record
     is put back to the server's version (or removed, if the server never had it), and the app
     tells the parent the change could not be saved.

   A permanent failure never blocks the changes queued after it, and the phone never keeps a
   change the server refused. Tests cover both kinds, including an entry created offline by a
   parent who was removed while offline.

### Reading

The sync service sends each device every row of the families its user is an active member of, then
keeps it up to date. The app never queries the backend directly for family data.

## Conflicts and deletes

- **The server is the authority.** What the backend stores is the truth that every phone converges
  to.
- **Edits:** the last change the server receives wins, field by field. Two parents editing different
  fields of one entry both keep their changes.
- **Deletes win.** Once an entry is deleted, a later edit to it from another phone is dropped.
- These rules are covered by tests that replay two phones' queued changes in both orders.

## Access

- **Sign-in** issues a short-lived token that both the backend and the sync service accept. The app
  refreshes it in the background; logging keeps working offline with an expired token, and uploads
  resume after a refresh.
- **The backend's access rules** allow a user to read and write a row only if they are an active
  member of its `family_id`.
- **The sync service's download filter** uses the same condition. The two are kept identical and an
  automated test checks that a user who is not a member gets nothing from either.

### Invitations and membership

- The first parent creates the family and the baby profile, and becomes its owner.
- The owner creates an invitation: a single-use code that expires after 72 hours and can be revoked.
  Only a hash of the code is stored.
- The second parent signs in with their own account and enters the code; a server function checks
  it and adds them as an active member. In the first release, each account belongs to one family.
- The owner can remove the other parent. A removed parent stops receiving the family's data, and
  their app deletes its local copy when it sees it has lost access.
- Records keep their `author_id` when an author leaves; the timeline shows them as a former member.

## On the phone

- **Signing out clears the local database**, including anything still in the upload queue, after
  warning the parent if unsynced changes would be lost.
- The local database is excluded from platform backups and device transfers (principle 7). It relies
  on the device's own storage encryption.
- Logs carry identifiers and error codes, never entry contents.

## Testing

- Access-rule tests run against a local copy of the backend: member, removed member, non-member and
  signed-out user, for every table.
- A parity test checks that the download filter and the access rules return the same rows.
- Conflict tests replay concurrent changes in both orders.
- An end-to-end check on two emulators: phone A goes offline, logs a feed, reconnects, and phone B
  shows it.

## Proof before building features

Before any tracker screens, a small spike proves the path end to end in an EU region: sign-in on two
emulators, one family, one `entry` created offline on one and shown on the other, and a delete that
wins over an edit. Its result decides whether this design needs changes.

## Open questions

- Settled 2026-12-22: when the owner deletes their account while another parent remains, ownership
  passes to that parent (`2026-12-22-delete-account-design.md`).
- Whether the hosted services' free tiers suit development. One of them deactivates projects after a
  week of inactivity.

## Change log

- 2026-12-18: created.
- 2026-12-18: a change the backend rejects is undone on the phone; temporary and permanent
  failures are told apart.
- 2026-12-18: sign-in question closed (email and password first; see the product scope).
