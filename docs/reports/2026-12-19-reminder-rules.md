# Report: Feed and nappy reminders, part 1 (the rules)

| | |
|---|---|
| Date created | 2026-12-19 |
| Last edited | 2026-12-19 |
| Author | Claude (Claude Code) |
| Human partner | Alexandros |
| Status | Complete for part 1; part 2 (screen and notifications) not started |
| Related | branch `claude/project-thread-io01xg`; design `docs/superpowers/specs/2026-12-18-reminders-design.md`; plan `docs/superpowers/plans/2026-12-19-reminder-rules.md` |

## Task

"If there are long gaps between nappies or meals we could ask the user if they forgot to register
it. E.g. more than 6 hours. Or even better we could also have a reminder option for nappies and
meal that sends a notification to the user to feed the baby." Later: "If offline maybe it caveats
that given is offline it might not be accurate." Goal: design the reminders (blueprint step 5,
journey J8) and build the logic that decides when they ring and what they say.

## Context

The blueprint fixed the outline: reminders are worked out on each phone, settings are per phone,
no server sends them. Logging exists over an in-memory store; saving to the phone's database
(logging part 2) is in another thread. So only the rules can be built now; the notifications need
real entries and a real last-sync time.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Who gets reminders | Each parent for their own phone; one family setting ringing both | Each parent, own phone | One parent is usually on duty at night | Alexandros (decision card) |
| Offline caveat | None; a line in the notification | A line when the phone has not synced in the 30 minutes before the reminder | Asked for by Alexandros; 30 minutes is the agent's call | Alexandros (caveat), agent (30 min), approved with the design |
| Quiet hours | Drop the reminder; hold it to the end | Hold it to the end; it rings only if nothing newer was logged | A parent who set quiet hours wants sleep, not a lost reminder | Agent, approved with the design |
| "Forgot to log?" | One check over everything; feeds and nappies separately | Separately; health entries never count | His words were about gaps between nappies or meals | Agent, approved with the design |
| Starting values | None; 3 h feeds and nappies, 6 h forgot, 22:00–07:00 quiet | Those, only as where the picker starts; everything off by default | His six hours; the clickable draft's three | Agent, approved with the design |
| Sign-out | Keep settings; clear them | Clear | Another parent may sign in next | Agent, approved with the design |
| Same start and end of quiet hours | All day quiet; no quiet hours | No quiet hours | A reminder that never rings is worse than one that rings | Agent |
| Order of reminders due at the same time | Any; by kind | By time, then feed, nappy, forgot feed, forgot nappy | Stable, testable order | Agent |
| Execution | Agent per task; inline | Inline, then one review of the branch | Two small tasks sharing types | Agent |

## What was done

- `reminders/Reminders.kt`: `ReminderKind`, `QuietHours.ringTime`, `ReminderSettings`, `Reminder`
  and `dueReminders(book, feedRunning, settings, shown)`.
- `reminders/ReminderText.kt`: `ReminderText` and `reminderText(reminder, now, lastSynced)`, with
  the wording from the design and the offline line.
- Tests: `RemindersTest` (17) and `ReminderTextTest` (7).
- The design, the plan and this report.

## Verification / evidence

All local, in a cloud container, on commit `ce66cb9` plus these docs.

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| Due times, quiet hours, once per gap, running feed, health ignored | `RemindersTest`, 17 tests, values from the design | All pass | 17 passed | ISOLATED | PASS |
| Wording and offline line | `ReminderTextTest`, 7 tests, strings copied from the design | All pass | 7 passed | ISOLATED | PASS |
| Tests were red first | Each test file compiled against missing code before the code was written | Compile failure | Unresolved references | ISOLATED | PASS |
| Style, smells, lint, all unit tests, coverage, mutation, screenshots, build | `scripts/local-ci.sh --no-post` | All green | All green after one detekt line-length fix in the test | STATIC / ISOLATED | PASS |
| Schema, emulator and two-phone tests | same script | — | Skipped: no Postgres, no KVM, live services | — | NOT_ASSESSED (untouched by this change) |
| Notifications on a phone | — | — | Not built yet (part 2) | — | NOT_ASSESSED |
| Independent review | `code-review` over `origin/main...HEAD` | No blocking findings | No findings | STATIC | PASS |

## Outstanding / next steps

- Part 2: the Reminders screen (from Family), storing settings on the phone, scheduling,
  notifications, the permission prompt, tapping into the right form. Needs logging part 2 (entries
  in the phone's database) and a last-sync time from the sync layer.
- With quiet hours, a feed reminder and a "forgot" question can both be held to the same morning
  time and ring together. Part 2 may want to show only the "forgot" one; not decided.
- Times are local date-times like the rest of `logbook`, so a daylight-saving change can shift a
  reminder by an hour. Revisit when entries carry their time zone.
- Medicine-dose reminders stay in "Later".

## References

- Blueprint: `docs/superpowers/specs/2026-12-18-app-blueprint.md` (step 5, J8).
- Sync design: `docs/superpowers/specs/2026-12-18-sync-design.md`.

## Change log

- 2026-12-19: created.
