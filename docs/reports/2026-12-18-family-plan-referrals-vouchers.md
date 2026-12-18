# Report: family plan, referrals and vouchers design

| | |
|---|---|
| Date created | 2026-12-18 |
| Last edited | 2026-12-18 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (design only) |
| Related | branch `claude/project-thread-ebmxeh` |

## Task

"We should have a referral scheme and users with vouchers might be able to get the app for free."
Goal as understood: decide how nestbaby will pay for itself once other families use it, and design
referrals and vouchers that can make it free for some families. Keeping personal data from being
mixed up between families was handled in a separate task; this design keeps reward records apart
from baby data.

## Context

The product scope listed subscriptions and paywalls as out of scope, so the pricing model was open.
The first release is for one family and charges nothing, so nothing is built now.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Pricing model | Free core plus paid family plan; subscription only with trial; one-off paid app; decide later | Free core plus paid family plan | Logging stays free so a referred family can start at no cost; the paid plan covers the real storage cost (photos) | Human |
| How free access is granted | Store promotion codes; server-side coverage record; alternative billing programmes | Server-side coverage record | Store codes give only time-limited trials that then charge; alternative billing is country-limited and not needed while nothing is sold | Agent, shown to human |
| Who is covered | Per parent; per family | Per family | One plan, voucher or referral covers both parents | Agent, shown to human |
| Referral reward | Various | 1 month to both families after 7 logging days, at most 12 months | Rewards real use, limits abuse | Agent, shown to human |
| Plan ends | Delete or lock paid data; read-only | Read-only, nothing deleted | Families never lose records | Agent, shown to human |

## What was done

- New design: `docs/superpowers/specs/2026-12-18-family-plan-referrals-vouchers-design.md`.
- Scope: a paid family plan with referrals and vouchers added under "Later"; the out-of-scope line
  now excludes paywalls on logging or sync.

## Verification / evidence

Documentation only; no code changed. Checked the store's published rules on promotion codes and
payments (references below). CI runs on the pull request.

## Outstanding / next steps

- What the paid plan unlocks beyond photos, and prices: decided when the plan is built.
- Code format, Settings wording, offline caching of coverage, store subscription checks: left to
  the builder (listed in the design).

## References

The app store's developer pages on promotion codes, promotions and its payments policy (read
2026-12-18; links in the pull request).

## Change log

- 2026-12-18: created.
