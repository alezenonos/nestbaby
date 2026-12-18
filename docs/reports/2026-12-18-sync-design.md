# Report: local-first sync design

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (design proposed; spike not started) |
| Related | Branch `docs/sync-design`; spec `docs/superpowers/specs/2026-12-18-sync-design.md` |

## Task

The human chose a hosted backend in an EU region plus a separate sync service for local-first use,
said that local-first is important, and asked for the sync design. Repository docs must name no
vendors or technologies.

## Context

The product scope (merged) requires two parents with separate accounts sharing one baby's records,
offline logging, server-enforced access and EU data location. The services were compared outside the
repository; the human confirmed the choice on 2026-12-18.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Backend and sync services | Several compared outside the repo | Hosted relational backend in the EU plus a separate sync service | EU data location with local-first sync | Human |
| Where data is read from | Backend directly; local database only | Local database only; a sync client keeps it current | Local-first is a hard requirement | Agent |
| Identifiers | Server-assigned; client-generated UUIDs | Client-generated UUIDs | Offline creates need no round trip, and uploads are idempotent | Agent |
| Conflicts | Custom merge; server-authoritative last write wins per field, deletes win | The latter | The sync service's documented default; two parents rarely edit the same entry | Agent |
| Live timer | Local-only timer; a synced entry with no end time | A synced entry with no end time | Survives restarts, and the other parent sees and can stop it | Agent |
| Invitations | Link; code | Single-use code, 72-hour expiry, stored hashed, revocable | Simple, works across devices, meets principle 3 | Agent |
| Families per account | Many; one | One in the first release | Matches the one-baby, no-carers scope | Agent |

## What was done

- Added `docs/superpowers/specs/2026-12-18-sync-design.md`.
- Pointed the scope spec's open questions at it.
- Added this report.

## Verification / evidence

- Checked the sync service's documentation (2026-12-18) for its write path, per-user download
  filtering, conflict handling (server-authoritative, per-field last write wins, deletes win) and
  that an EU hosting region exists.
- Searched both new files for vendor and technology names: none.
- Documentation only; CI runs on the PR.

## Outstanding / next steps

- The spike in the spec: two emulators, one family, an offline entry syncing, in an EU region.
- Open questions in the spec: sign-in methods, owner account deletion, free-tier suitability.
- Not confirmed from documentation: whether the sync client offers a single call that clears local
  data on sign-out. The spike will show it.

## References

- `docs/superpowers/specs/2026-12-18-product-scope.md`

## Change log

- 2026-12-18: created.
