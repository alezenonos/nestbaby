# Report: putting "Save a copy" in the build order

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete for this step (scope and blueprint); the export design and code not started |
| Related | Branch `claude/project-thread-zgvapx` |

## Task

The human asked whether the app should back up data to a cloud drive (two named services), and let
families move to other apps by exporting a CSV like the one their current app exports. Goal as
understood: decide what to build for export and backup, and where it sits in the build order.

## Context

Exporting the family's data was in step 8 ("Leaving") of the blueprint and under "Later" in the
scope. Server backups were already decided separately. The first release is Android only.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to build first | Manual "Save a copy" through the phone's save screen; automatic copy to the parent's cloud drive; both | Manual copy now, automatic copy designed later | The phone's save screen already reaches cloud drives, the phone and email with no sign-in to another service inside the app; the importer gives restore | Human (decision card) |
| When | Keep in step 8; straight after import | Step 6b, after import | Shares the file code with import | Human (decision card) |
| A cloud service the phone platform cannot write to | Build a workaround; wait | Wait for another platform | The platform's provider offers no way for an app on this phone platform to write to it | Agent (checked against the provider's absence of any API for this platform) |
| Who can save a copy | Either parent; owner only | Either parent | Both parents see all records already | Agent (proposed to the human) |
| Columns | Copy the other app's columns; own names | Own names; the importer reads both | Docs and code stay independent of the reference app | Agent (asked the human) |

## What was done

- `docs/superpowers/specs/2026-12-18-app-blueprint.md`: step 6b and journey J12 added, export taken
  out of step 8, decision and author's calls recorded, export design listed as a later design.
- `docs/superpowers/specs/2026-12-18-product-scope.md`: export moved from "Later" to "Next"; the
  automatic cloud copy added to "Later".

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Docs name no vendors or the reference app | Read the diff | No product names | None found | STATIC | PASS |
| Build and tests unaffected | Not run: documentation-only change | n/a | n/a | n/a | NOT_APPLICABLE |

## Outstanding / next steps

- The export design: file columns, the read-me, restoring without duplicating rows, the warning text.
- Whether the columns should match the other app's export exactly (asked, not answered).
- A design for the automatic cloud copy, after step 8.
