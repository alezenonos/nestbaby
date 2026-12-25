# Report: start the family from another app's file

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | In progress: open pull request, to be merged after the first release |
| Related | branch `claude/project-thread-7svajj` |

## Task

After installing the test build: "when logging in, there could be an option straight away to import my baby's
profile from another app [...] why should i create a new baby?" and "when creating a baby's profile, shouldn't
sex be an important detail to add?". Goal: the first screens offer the file, which fills in the baby, and both
ways of making a profile can take the sex.

## Context

A parent had to type the baby's profile before the Family tab offered the import, although the file holds the
name, birth date and sex. The sex could only be given on the growth screen.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| When to build | Now, or after the first release | Build now, merge after the release | The release build stays as tested | Human (card, 2026-12-25) |
| Screens | One-page design | As designed | Shown before building | Human saw the design; wording is the agent's |
| Sex | Required, or optional | Optional | Only the growth curves need it | Agent, in the design |
| Saving the sex | New server function, or a second request | A second request, as the signed-in owner | The access rules already allow it, so no database change | Agent |
| The second request fails | Fail the profile, or go on | Go on | The family exists by then; the growth screen asks for the sex | Agent |
| The file while the family is made | Keep in memory, or on disk | Memory | No private file is left behind; the Family tab is the way back | Agent |
| Invite for the other parent | Before or after the import | After | The parent came to bring the file in | Agent, in the design |

## What was done

- `family/FamilyFlow.kt`: `FoundProfile` step, `FoundBaby`, and `saveProfile` takes the sex.
- `importing/SetupImport.kt`: reads the file, shows the baby in it, waits for the family, hands the file to
  `ImportFlow`, then opens the invite. `ImportFlow.kt`: the reasons a file is refused are shared (`readOneBaby`).
- `sync/backend/BackendFamily.kt`: saves the sex after creating the family.
- `ui/family/`: the third button, the filled-in profile and the optional sex; `ui/AppRoot.kt` opens the import.
- README and both design documents.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The file fills in the baby; what it lacks, or a future birth date, is left open | `SetupImportTest` | As in the import design | As expected | ISOLATED | PASS |
| The import opens only once the phone has the family, then the invite | `SetupImportTest` | As in the import design | As expected | ISOLATED | PASS |
| A file left behind, or still being read, never reaches a later family | `SetupImportTest` | Nothing brought in | As expected | ISOLATED | PASS |
| The sex goes with the profile | `FamilyFlowTest` | Sent when given | As expected | ISOLATED | PASS |
| The screens look as designed | Screenshot references, looked at | As designed | As expected | ISOLATED | PASS |
| All local suites | `scripts/local-ci.sh` | Green | Green, except the emulator and two-phone suites, skipped here | ISOLATED | PARTIAL |
| The server stores the sex sent after creating a family | None: the live test family already exists, so its accounts cannot create one | Stored | Not run | INTEGRATED | NOT_ASSESSED |
| The whole path on a phone: file picker, profile, import, invite | None | Works | Not run | DEPLOYED | NOT_ASSESSED |

The tests were written before the code but first run together with it, so they were not seen failing first.

## Outstanding / next steps

- Try the whole path on a phone with a new account before a release that includes it.
- The app does not notice a file whose text another app garbled on the way (seen on a real import). Not part of
  this change.
- `SignOutTest` ("without a connection the phone still signs out") failed once while other checks ran beside it,
  and passed alone and in the full run. It is older than this change and does not touch it.
- To merge after the first release is on both phones (human).

## References

- `docs/superpowers/specs/2026-12-21-import-design.md`, `2026-12-18-accounts-and-family-design.md`

## Change log

- 2026-12-25: created.
