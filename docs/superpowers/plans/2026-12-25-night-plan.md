# Night plan: plan

Design: [`2026-12-25-night-plan-design.md`](../specs/2026-12-25-night-plan-design.md). Each step starts with a failing
test; the check is what shows it done.

1. **Server** (`supabase/migrations`, `powersync/sync-config.yaml`): both tables, parents only. Check:
   `night_plan.test.sql` and the parity check.
2. **Whose turn** (`night/NightPlan.kt`): who is on, until when, swaps. Check: `NightPlanTest`.
3. **Keeping it** (`night/NightRows.kt`, `night/NightPlans.kt`, `sync/`): Check: `NightPlansTest`, `SyncedTablesTest`.
4. **Quiet reminders** (`reminders/`): Check: `OffTurnsTest`, `ReminderSchedulerTest`.
5. **What the night screen says** (`night/NightSteps.kt`): Check: `NightStepsTest`.
6. **The mornings** (`night/NightRatings.kt`): Check: `NightRatingsTest`.
7. **Screens** (`ui/night/`): Check: screenshots; `NightScreenTest` on an emulator.
8. README, scope, privacy policy, report, full checks, review.
