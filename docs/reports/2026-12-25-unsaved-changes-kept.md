# Report: a change the phone could not save is no longer lost

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | issue #136, branch `claude/project-thread-059ag4` |

## Task

Fix issue 136, one of the four open findings of the audit that can lose what a parent logged. He asked for the open
issues to be fixed before he installs a new version, each in its own pull request.

## Context

The finding came from reading the code, so it was first looked for in main. It was there: when the phone's database
refuses a change (a full phone, say), the form has already closed, and the change was dropped without a word.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What happens to a change that fails | keep the form open; keep the change and offer to try again | keep the change | One place covers every form, quick button and edit, and the parent never types it twice | Agent, from the issue's two suggestions |
| How the parent hears | a passing message; a question | a question over any screen, "Try again" or "Later" | It must not be missed, and the message at the bottom may just have said "saved" | Agent |
| After "Later" | drop it; keep it | keep it, and try again with the next change | Nothing is lost while the app is open | Agent |
| Other changes meanwhile | hold all; hold none; hold those about the same entry | the same entry | A stop saved before its start would change nothing, and the start would then run for ever. Other entries need not wait | Agent |
| Where the count lives | a parameter of each store; the scope they save on | the scope (`PhoneSaves`) | A new store is counted without anyone remembering to | Agent |
| Kept changes when the app closes | write them elsewhere; say so | say so | The usual cause is a full phone, where nothing can be written | Agent |

## What was done

- `logbook/PhoneSaves.kt` (new), `logbook/FamilyWrites.kt`: a change that fails is kept in order, counted and tried
  again. Signing out forgets it, and it is never saved in another family.
- `logbook/DatabaseEntryStore.kt`, `DatabaseMemoryStore.kt`, `HealthProfile.kt`: each change names what it is about. An
  entry, and an edit of one, keeps the clock it was made on, however late it is saved.
- `ui/NotSaved.kt` (new), `ui/SavedBar.kt`: the question.
- README: what happens when the phone cannot save.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A change that fails is kept, told of, tried again in order, and never saved in another family or after a sign-out | `PhoneSavesTest` | as in issue 136 | as expected | ISOLATED | PASS |
| An entry or a corrected time saved late keeps its id, time and time zone | `DatabaseEntryStoreTest` | 14:00 in Nicosia is 12:00 UTC | as expected | ISOLATED | PASS |
| The question asks until the change is saved | `NotSavedTest` (emulator, GitHub only; not seen failing first, as there is no emulator here) | asks again; then goes | see the pull request | INTEGRATED | NOT_ASSESSED |
| The other suites | `scripts/local-ci.sh` | pass | see the pull request | ISOLATED | NOT_ASSESSED |
| A phone that is really full | by hand | the question shows | not run | DEPLOYED | NOT_ASSESSED |

## Outstanding / next steps

- A change not yet saved is lost when the app is closed by the phone or the parent; the question says so.
- Signing out does not count a change not yet saved in its warning. That is issue 137, the next pull request.
- Photos picked for a memory and an import keep their own messages when they fail; they are not part of this.

## References

- <https://github.com/alezenonos/nestbaby/issues/136>

## Change log

- 2026-12-25: created.
- 2026-12-26: an edit saved late also keeps the clock it was made on (review of PR 159).
