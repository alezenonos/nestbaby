# Report: Policy links and consent when creating an account

| | |
|---|---|
| Date created | 2026-12-22 |
| Last edited | 2026-12-22 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review and CI) |
| Related | Branch `claude/project-thread-gpa8te` |

## Task

Alexandros: "Add the policy link with the tick to agree when signing up".

## Context

The app keeps health information about a baby, which EU privacy law allows here only with explicit
consent, and the app store asks every app for a privacy policy linked in the app. The Create account
form had neither a link nor a box.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What the box says | agree to everything at once; agree to health information only | health information only, with the terms and policy in the line below it | Consent has to stand apart from the terms, and a privacy policy is shown, not agreed to | Agent, stated in the policy draft; the box itself asked for by the human |
| When it is asked | sign-up; baby's profile | sign-up | "when signing up". The wording covers a parent and a guest | Human |
| An unticked box | button off; a message | a message, like the form's other checks | A greyed button does not say what is missing | Agent |
| Record of consent | a new table; the account's own details | the version agreed to, in the account's own details; the account's creation time says when | No change to the live server | Agent |
| Where the pages are | the repository; a website | `docs/legal/` in this repository, naming the providers | Free, no setup, and public as the app store asks | Human (decision card) |

## What was done

- `CreateAccountScreen`: the box (`HealthConsent`) and the two links (`PolicyLinks`).
- `AccountFlow.createAccount` asks for the tick before it asks the service, and sends the version.
- `account/Policy.kt`: the two addresses and the version. `BackendAccounts` keeps the version under
  `agreed_policy`.
- The accounts design says so. The restore runbook now says backups are deleted after 40 days, as the
  policy does.
- `docs/legal/privacy-policy.md` and `docs/legal/terms.md`: the pages the links open. They are in this
  change because the links do not work without them.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| No tick, no account: a message, and the service is not asked | `AccountFlowTest`, seen to fail without the check | "Without it no account is made" | passes | ISOLATED | PASS |
| The version agreed to is handed to the sign-in service | `AccountFlowTest` | the date on the drafted pages, 2026-12-22 | passes | ISOLATED | PASS |
| The box starts empty and the form fits a phone | `CreateAccountScreenshot` | empty box, both links | as expected | ISOLATED | PASS |
| Whole suite | `scripts/local-ci.sh` | all green | see the PR comment | ISOLATED | see PR |
| The backup storage deletes copies after 40 days | the human partner says the setting was changed | 40 days for both kinds of copy | not seen by the agent | EXTERNAL | NOT_ASSESSED |
| The live service stores the version with a new account | | | not checked | INTEGRATED | NOT_ASSESSED |
| Tapping the links and the box on a phone, large font, screen reader | | | not checked | INTEGRATED | NOT_ASSESSED |

## Outstanding / next steps

- The pages are not lawyer-checked. No postal address, by the human partner's choice for now.
- **Before other families join:** the sync service's data agreement has to be accepted and its region
  confirmed; the backup job handles data unencrypted on the CI provider's machines, whose published
  data agreement does not name free accounts; the backup storage's agreement may need accepting.
- People who already have an account are not asked. Today those are the owner's own and the test accounts.
- Consent can be withdrawn only by writing in; deleting an account in the app is not built.
- The account's details can be changed by its owner, so the record is good for ordinary use, not as
  tamper-proof evidence.
- When the policy changes in a way that matters, `POLICY_VERSION` changes and people need asking again;
  nothing does that yet.
- With a 40-day limit the monthly copy adds little over the daily ones; the backup job still makes it.

## Change log

- 2026-12-22: created.
