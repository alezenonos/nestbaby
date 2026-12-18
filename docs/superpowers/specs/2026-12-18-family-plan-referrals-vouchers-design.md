# Family plan, referrals and vouchers

| | |
|---|---|
| Created | 2026-12-18 |
| Status | Proposal; pricing model chosen by the human partner on 2026-12-18 |
| Builds | After the first release. The first release is for one family and charges nothing |

## Why

Once other families use nestbaby, it needs to pay for itself without putting the everyday logging
behind a payment. Referrals help it spread from family to family, and vouchers let us give it free
to people we choose (friends, testers, partner clinics, hardship).

## Decided

- **Free core, paid family plan.** Logging feeds, nappies and health, memories as text, and syncing
  between the parents' phones stay free for good. One subscription per family unlocks the paid
  extras.
- **Referrals and vouchers can make the plan free**, for a period or for good.

## Goals

- A family pays once for both parents, never per parent.
- A voucher or referral covers the whole family, whichever parent redeems it.
- A referred family can start without paying, so sharing a code costs the friend nothing.

## Non-goals

- Cash rewards, points or credit that can be spent elsewhere.
- Selling vouchers, or vouchers bundled with a payment.
- Leaderboards or public referral counts.

## Anti-goals (failure even if it works)

- A code that reveals anything about the family that shared it.
- Reward records stored with, or joinable to, baby records in a way that could expose entries to
  another family.
- A code shared publicly that lets a stranger join a family. Referral codes and invitation codes
  are different things and look different.

## Constraints

- The app store's own promotion codes only give a **trial** of a subscription (a few days to three
  months), after which the family is charged. They cannot make the plan free for good. So free
  access is granted by our server, not by the store.
- The store's payment rules apply when a user pays for digital features. A free grant that nobody
  paid for is outside them; a voucher that is sold, or tied to a purchase, is not. Hence the
  non-goal above.
- Codes are checked by the server; the app never decides on its own that a family is covered.
- European data protection rules apply: referral records hold the minimum, and are deleted with the
  family.

## Approaches considered

1. **Store promotion codes only.** No server work, but trials only, a card is needed up front, and
   referrals can't be tracked. Rejected: can't deliver "free for good".
2. **Server-side entitlement (chosen).** The server keeps one record of what covers each family:
   a store subscription, a voucher or referral months. The app asks the server whether the family
   is covered. Works for every case, and keeps rewards apart from baby data.
3. **Alternative billing programmes.** Only in some countries and needs enrolment. Not needed while
   nothing is sold outside the store.

## Design

### What the paid plan unlocks (proposal)

Photos on memories and entries (the real storage cost), plus later extras such as trends and
export. Exact list and prices are set when the plan is built.

### Coverage

A family is covered while any of these is active:

| Source | Ends |
|---|---|
| Store subscription | When the store says it lapsed |
| Voucher | At its end date, or never for a "free for good" voucher |
| Referral months | At the date the earned months run out |

Earned time stacks on top of the latest end date. When coverage ends, nothing is deleted: paid
features become read-only, and the family keeps every record.

### Vouchers

- Created by us, never in the app. Each has a type (single use, or up to N uses), a reward (N
  months, or free for good) and an expiry date for redeeming.
- A parent enters the code in Settings. The server checks it, records the redemption against the
  family and replies with the new coverage.
- One redemption of a given voucher per family. Codes are stored hashed, as invitation codes are.
- Wrong codes are rate-limited per account.

### Referrals

- Each family has one referral code, shown in Settings with a share button.
- A new family enters it when it creates its family (or within 14 days after).
- The referral counts once the new family has logged on 7 different days. Then both families get
  1 month; a family can earn at most 12 months from referrals in total.
- The family that shared the code sees only a number ("2 families joined"). No names, emails,
  babies or dates of the other family.
- Rules: a family can't use its own code, a family can be referred once, a parent who already
  belongs to a family can't be counted as a new one, and accounts that leave and rejoin don't
  count again.

### Data

New tables, separate from baby data and never synced to phones in full:

| Table | Holds |
|---|---|
| `voucher` | `id`, `code_hash`, `reward`, `max_uses`, `redeem_by`, `created_at`, `revoked_at` |
| `voucher_redemption` | `voucher_id`, `family_id`, `redeemed_by`, `redeemed_at` |
| `referral_code` | `family_id`, `code_hash`, `created_at` |
| `referral` | `referrer_family_id`, `referred_family_id`, `status`, `qualified_at` |
| `coverage` | `family_id`, `source`, `starts_at`, `ends_at` |

- Parents can read only their own family's coverage and their own referral count; they can't read
  `referral` rows or other families' redemptions. Enforced by the server and covered by tests, as
  for family records.
- Redeeming and qualifying run on the server only.
- All rows for a family go when the family is deleted. A referral row keeps no link to a deleted
  family.

## Scope change

The product scope lists "Subscriptions and paywalls" as out of scope. With this design it moves to
"Later": a family plan with referrals and vouchers, after the first release.

## Left to the builder

- Code format (length, alphabet without look-alike characters).
- Wording of the Settings screens.
- How the app caches coverage while offline (proposal: trust the last answer for 7 days).
- Store subscription checks and their server notifications.
