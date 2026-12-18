# Report: app blueprint

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code, cloud session) |
| Human partner | alezenonos |
| Status | Complete (blueprint approved; documentation only) |
| Related | Branch `claude/project-thread-m1ab4b`; spec `docs/superpowers/specs/2026-12-18-app-blueprint.md` |

## Task

The human asked to "think through the architecture diagrams, user journeys and early designs", then
to update the existing drafts and "think through other things as well". Goal as understood: one
agreed picture of the whole app that later changes are checked against.

## Context

The product scope and the sync design were merged. After they were written the human pulled feed and
nappy reminders forward and asked for an import of history from another app, including photos.
Clickable screen drafts and two diagrams existed outside the repository and predated those
decisions. Nothing in the repository showed the whole app in one place.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How to record the picture | One short blueprint plus later per-feature designs; one large design now; visual drafts only | One short blueprint | One page to check against; documents stay narrow; photo and reminder details designed close to when they are built | Human |
| Who the first release is for | The human's own family; other families soon | Own family, no public release line | Sets the build order by what that family needs | Human |
| Build order | Several | Logging and sync, then import, then photos | The family already has history in another app | Human |
| Photos | First release; planned step after import; undecided | Planned step after import | Important to the family, but a real piece of work (file storage, encryption, shared key) | Human |
| Phone platform | Android only; plan for another platform | Both parents on Android for the first release | Matches the repository | Human |
| Sign-in | Email and password; outside providers | Email and password first, two outside providers later | Smallest first step | Human |
| Dark theme | With the first logging screens; later | Later | The human's choice; the accepted cost is re-recording screenshots then | Human |
| Reminders before import | Either order | Reminders first | Small, depends only on logging | Agent, approved |
| What resets a reminder | Own entries only; either parent's | Either parent's entry, on each phone when it arrives | The reminder is about the baby, not the parent | Agent, approved |
| Re-import and undo | Overwrite; add missing only | Add missing only; never overwrite edits or revive deleted rows; undo hides the import's rows instead of deleting them | Fits "deletes win" in the sync design, allows a fresh import after undo, and leaves other imports alone | Agent; the undo mechanism was changed after approval following a review finding |
| Edit history on an entry | Full history; last change only | Last change only (`updated_by`) | One field instead of a history table | Agent, approved |
| Memory detail screen | None; a screen with edit and delete | A screen with edit and delete | Deleting a memory was implied by the photo outline but had no screen | Agent, approved |
| Leaving (remove, delete account, export) | Early; last | Last, but before any other family uses the app | One family does not need it yet | Agent, approved |

## What was done

- Added `docs/superpowers/specs/2026-12-18-app-blueprint.md`: build order, journeys, screen map,
  component and flow diagrams, data-model additions, decisions and open questions.
- Product scope: new "Next, in this order" list (reminders, import, photos); sign-in question
  closed; dark theme and outside-provider sign-in under "Later"; pointer to the blueprint.
- Sync design: sign-in question removed from its open questions.
- Outside the repository: the screen drafts gained sign-up, reminders, import, import summary and
  entry screens, and the two diagrams gained reminder, import and photo notes.
- Added this report.

## Verification / evidence

- Documentation only; no code changed, so `./gradlew ci` was not run for this change.
- A fresh reviewer read the blueprint as a builder with no access to the conversation and returned
  seven questions. Three went to the human (platform, sign-in, dark theme) and are answered in the
  document; the rest were settled in the document as the author's calls or as pointers.
- The diagrams' rendering on the repository host was not checked.

## Outstanding / next steps

- Open: which screen tells a parent that the server refused a change; what happens when the owner
  deletes their account.
- Each of reminders, import and photos needs its own design before it is built. The photo design's
  main question is the family key.
- The data-model additions (`updated_by`, `source`, `import_id`, the `import` table, photo file names)
  are not yet in the sync design or the schema.
- The memory detail screen has no draft.

## References

- `docs/superpowers/specs/2026-12-18-product-scope.md`
- `docs/superpowers/specs/2026-12-18-sync-design.md`

## Change log

- 2026-12-18: created.
- 2026-12-18: undo mechanism changed after a review finding on the pull request.
