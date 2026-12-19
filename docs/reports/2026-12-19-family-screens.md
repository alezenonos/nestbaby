# Report: Family screens (baby profile, invite, join, Family tab, sign out)

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete, pending review |
| Related | branch `claude/project-thread-m1ab4b`; second of three pull requests for the app side of `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`; follows `2026-12-18-account-screens.md` |

## Task

The owner approved a three-part build plan for the screens of the accounts and family design
("OK"), and asked "how do both parents see the same baby in the app?". Goal of this part: a
signed-in parent can create the baby's profile, make an invite code, or join with one, so that both
parents are in one family; the Family tab shows the real family and signs out.

## Context

The account screens (part one) are merged: a parent can sign in, and a parent without a family
reached a choice screen whose two buttons were switched off. The server functions for creating a
family, creating an invite code and accepting one are live and tested. The tabs still show sample
entries; connecting them to the phone's database is separate work.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| How the birth date is entered | A date picker; a text field | A text field read as day-month-year, strictly (31-02 is refused), today allowed, later refused | One rule that is unit-tested; the design asks for day-month-year and not in the future | Agent, from the design |
| A code of the wrong shape | Send it to the server; refuse it on the phone | Refused on the phone with the same message as a wrong code | It cannot be a code, and it should not use up one of the five tries an hour | Agent |
| The parent's name sent to the server | Ask again; use the name given at sign-up | The name given at sign-up, read from the account; "Parent" if the account has none | The design asks for the name once, at sign-up | Agent, from the design |
| After the profile is saved | Go straight to the tabs; show the invite screen | The invite screen, with "Skip for now", then the tabs once the phone has the family | Design: "Shown once after the baby's profile" | Human (design) |
| "Family shows whether a code is active" | Add a server function to read it; leave it out | **Left out of this change** | Invitations are deliberately not readable from a phone, so this needs a server change and its access tests; it is listed under outstanding items for the owner | Agent, for the owner to confirm |
| The tabs' header and Family tab | Leave the sample; show the real family | Real baby name, age, parents and join dates when signed in; the sample only in a build without backend settings | Otherwise both parents would see a sample baby after joining | Agent |
| Sign out | Sign out at once; warn first | Uses the existing guard: asks first when changes have not uploaded | Sync design, "On the phone" | Human (design) |

## What was done

- `family/FamilyForms.kt`: the rules for the baby's name, the birth date and the invite code, and
  the code's two-groups-of-five display and share text.
- `family/FamilyService.kt`: what the screens ask the server for, and the mapping from the
  server's refusals to results.
- `family/FamilyFlow.kt`: which screen and message follow each answer. One request at a time; an
  answer that arrives after the parent left the screen is dropped.
- `family/FamilyView.kt`: the signed-in parent's family, baby and parents, built from the phone's
  copy. This is also what the logging work will read to know the family, the baby and who is who.
- `sync/backend/BackendFamily.kt` and two additions to `Backend`: the calls to the server and the
  watch on the phone's copy.
- `ui/family/`: the choice, baby profile, invite, join and waiting screens. `ui/AppRoot.kt` shows
  them and the sign-out warning. `ui/FamilyScreen.kt` and the header show the real family.

## Verification

| Claim | Check | Expected (source) | Actual | Evidence | Status |
|---|---|---|---|---|---|
| Baby name 1 to 100 characters, trimmed | `FamilyFormsTest` | server rule on the baby's name | passes | ISOLATED | PASS |
| Birth date is day-month-year, a real date, not after today | `FamilyFormsTest` | design, "The baby's profile" | passes | ISOLATED | PASS |
| Invite code: 10 characters, no look-alikes, case and spaces ignored, shown in two groups of five | `FamilyFormsTest` | design, "Invite the other parent" and "Join with a code" | passes | ISOLATED | PASS |
| Messages and screen changes for each server answer, including the design's sentence for a code that does not work | `FamilyFlowTest` | design, "What a parent sees" | passes | ISOLATED | PASS |
| The family view lists only the parent's own family, active parents, owner first | `FamilyViewTest` | sync design, access | passes | ISOLATED | PASS |
| The sign-out warning counts the changes | `SignOutGuardTest` | sync design | passes | ISOLATED | PASS |
| Screens render as intended | 10 screenshot tests, references looked at by the agent | readable, nothing clipped at 390 x 844 | as expected | ISOLATED | PASS |
| Whole local check | `scripts/local-ci.sh` | no suite fails, test strength at least 90% | eight suites pass, test strength 91%; schema, emulator and two-phone suites skipped here | ISOLATED | PASS for the eight; the three skipped are NOT_ASSESSED locally |
| The adapter's calls against the real server (create family, create code, join) | none in this change; the two-phone test makes the same three server calls directly, not through the adapter | - | - | - | NOT_ASSESSED |
| The whole journey on a device: profile, invite, share sheet, join on a second phone, tabs appear after the first sync | none (no emulator in the agent's container); part three adds the two-phone test | - | - | - | NOT_ASSESSED |
| Screen reader and large-font behaviour | none | - | - | - | NOT_ASSESSED |

Test order: tests first, seen failing (36 of the new tests failed against empty functions), then
the code.

Review: the code review skill ran over the diff and raised two findings, both fixed: opening the
invite screen from the Family tab replaced the tabs, losing what they held (the tabs now stay
underneath); and after leaving and reopening a screen mid-request an older answer could win, showing
an invite code the server had already withdrawn (each request now checks it is still the newest;
reproduced with a failing test first).

## Outstanding / next steps

- **Owner: try it on two emulators or phones** with backend settings: create the profile on one,
  make a code, join with it on the other.
- **"Family shows whether a code is active" is not built.** It needs a small server change (a
  function the owner's phone can ask) with its access tests. Owner to confirm it is wanted now.
- **The notice for a parent who was removed** from the family is not built; removing a parent is a
  later step of the blueprint. Such a parent lands on the choice screen.
- The tabs still show sample entries; the logging work connects them, using `FamilyView`.
- The parent's display name cannot be changed in the app yet (the server function exists).
- If the phone is offline right after saving the profile, the waiting screen stays until it
  reconnects; it offers only "Sign out".
- The account screens' flow (part one) still tells a late answer from a current one by the screen
  alone; the stricter check added here for the family screens would suit it too.
- Part three: the two-phone test of the join journey through these screens' logic.

## References

- Design: `docs/superpowers/specs/2026-12-18-accounts-and-family-design.md`
- Part one: `docs/reports/2026-12-18-account-screens.md`
- Server side: `docs/reports/2026-12-18-accounts-and-family-server.md`

## Change log

- 2026-12-19: created. Local check green on the second run; the first failed on code-smell findings
  (long lines, two misplaced classes, one long parameter list), fixed by restructuring.
- 2026-12-19: two findings from the automated review on the pull request, both reproduced with a
  failing test first and fixed: when the phone received the new family before the server's answer
  to creating it, the invite screen was skipped (the reset to the choice now waits for a pending
  request); and a keyboard with digits only could not type the birth date's hyphens (eight digits,
  05112026, are now read too). ISOLATED, PASS; on a device NOT_ASSESSED.
