# Report: the privacy policy covers crash reports and usage summaries

| | |
|---|---|
| Date created | 2026-12-24 |
| Last edited | 2026-12-24 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | In progress (awaiting review) |
| Related | branch `claude/project-thread-up9vt9`, PR 116 (the reports) |

## Task

"I added the posthog secret and did the dpa thing..what is next?" The next step of the
[runbook](../runbooks/turn-on-reports.md) is the policy: it must be true before a parent is asked.

## Context

PR 116 built the reports, off without a key. The key is now a repository secret, so the next release build
would ask parents while the policy still said the app has no analytics. No release has been made.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Where reports are handled | "some support access may be outside the EU", as the runbook drafted; name the US | stored in Germany, may be handled outside the EU including the US | The signed agreement allows exactly that, and applies the standard contractual clauses | Agent |
| How long they are kept | one year; one year and the clean-up | one year, and up to about two months more | The provider's pages say so, and say it covers crash reports | Agent |
| The version | the same day as the last one; the next day | 25 December 2026 | Two different texts must not carry one version | Agent |
| The policy text in the runbook | keep a copy; point to the policy | point to the policy | One copy cannot go out of step | Agent |

## What was done

- `docs/legal/privacy-policy.md`: the introduction, what is kept, why, the provider and how long. The other two
  pages carry the new date.
- `POLICY_VERSION`, kept with each new account, and its test.
- The runbook's step 2, now done.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| A new account keeps the new version | `AccountFlowTest`, failing before the change | 2026-12-25 | as expected | ISOLATED | PASS |
| The policy lists what a report holds | read against `ReportJson` | nothing sent is missing from the text | as expected | STATIC | PASS |
| Provider, transfers and clauses | read against the signed agreement and the provider's list of companies | the text says what they say | as expected | EXTERNAL | PASS |
| One year covers crash reports on the free plan | the provider's retention pages, 2026-12-24 | stated there | stated | EXTERNAL | PASS |
| The account is in the EU and discards addresses | the account's settings | both on | not seen by the agent | DEPLOYED | NOT_ASSESSED |
| Reports arrive and hold nothing else | the runbook's live check | as the design lists | not run | DEPLOYED | NOT_ASSESSED |
| The text meets the law | a lawyer | | not read by one | EXTERNAL | NOT_ASSESSED |

## Outstanding / next steps

- Merge this before the next release build.
- The human's: the store's data form (step 3) and the live check (step 4).

## Change log

- 2026-12-24: created.
