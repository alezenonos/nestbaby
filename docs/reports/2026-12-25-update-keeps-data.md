# Report: a check that an update keeps the phone's data

| | |
|---|---|
| Date created | 2026-12-25 |
| Last edited | 2026-12-25 |
| Author | Claude Opus 5.5 (Claude Code) |
| Human partner | Alexandros |
| Status | Complete (PR open, waiting for review) |
| Related | branch `claude/project-thread-ht173e` |

## Task

"I wouldn't want to lose any data when updating or upgrading" (owner, 2026-12-25). Nothing checked that an
update keeps what is only on the phone: photos (the server lets go of them), and changes not sent yet.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| Signing key for Google Play | Google's own; our current key | our current key, before the first upload | Play versions install over the test builds, so nothing is uninstalled | Owner (card, 2026-12-25) |
| How the previous version gets data | through its screens; through the app's own objects in an instrumentation test | the app's own objects (`NestBabyApplication`), so the data lands where the app keeps it | Steadier than screens; same storage, sign-in and keys the app uses | Agent |
| Previous version's copy of the test | the previous version's own; this version's copy added to it | this version's, copied into the previous version's tree | The first release's previous version (76f0131) has none; the test uses only long-standing APIs | Agent |
| Staying offline across the update | in-process disconnect; turn the phone's network off | the phone's network off (`svc wifi/data disable`) | The new version must start with the change still unsent | Agent |
| Previous version | latest `v*` tag; for the first release the test build on the owner's phone (3cd3723; first tries used the one before, 76f0131) | as stated | That is the version each release updates | Agent |
| Where it runs | CI on main; the Release workflow | Release, as suite `update` (DEPLOYED), test labelled C4 | It needs the live services and test account A; it takes turns with the two-phone tests | Agent |

## What was done

- `app/src/androidTest/.../update/UpdateKeepsDataTest.kt`: `seedBeforeTheUpdate` (sign in as A, an entry
  sent, a memory with a photo, then offline and an entry left unsent) and
  `C4_anUpdateKeepsEntriesPhotosAndUnsentChanges` (still signed in, both entries, the memory, the photo opens
  unchanged, the change still waits; online again it reaches the server; the test's rows are removed).
  Left out of the ordinary emulator runs (`notPackage`).
- `scripts/update-test.sh`: builds both versions, one emulator, install old, seed, `adb install -r` new, check;
  writes a JUnit-style summary; masks the password.
- `.github/workflows/release.yml`: job `update` (concurrency group `two-phone-sync`), gate reads it.
- README: the Releasing section names the check.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| The test compiles and passes lint | `:app:compileDebugAndroidTestKotlin`, `:app:ktlintCheck`, `:app:detekt` | pass | pass | STATIC | PASS |
| The summary carries the C4 outcome | `results.py` on a sample result file | C4 case and step outcome kept | as expected | ISOLATED | PASS |
| The check runs end to end on GitHub | hand Release run 51828629668 on the branch (9fa0fd0) | `update` job green, both halves pass | "Update keeps data" success: seed `OK (1 test)`, check after `adb install -r` `OK (1 test)`; 76f0131 → 9fa0fd0 | DEPLOYED | PASS |
| A stuck emulator cannot hold the two-phone turn | earlier tries | gives up within minutes | try 1 hung 45 min (no AVD found); after the fix try 2 failed in about 1 min, printing the emulator's output | DEPLOYED | PASS |
| The check fails when data is lost | not tried (would need a build that loses data) | fails | not run | — | NOT_ASSESSED |

## Outstanding / next steps

- Run it on the branch; then the owner moves the key to Google Play and sends the App integrity screenshot.
- A separate upload key later, once QA moves onto Play's internal testing track.

## Tries on GitHub

1. Run 51807430333: the emulator never found its device and the script waited; cancelled at 45 minutes,
   which held the two-phone queue. Fixed: boot gives up after 5 minutes, each half 10 minutes, the step 30.
2. Run 51813079648: failed fast and showed why (avdmanager and the emulator used different folders).
   Fixed: `ANDROID_AVD_HOME` set for both.
3. Runs 51819413078 and 51825248844: the first entry was dropped, because the test made the app's stores
   after signing in and logged before they knew the family. Fixed in the test; the same short gap in the
   app (screens before stores) is closed by the separate commit "a change made just before the family is
   known waits for it" (report 2026-12-25-changes-wait-for-the-family.md).
4. Run 51828629668: passed.
5. Runs 51833796926 (fb44073) and 51836280221 (60e7b9e): passed, now also asking the server for both
   entries. The second run's test build is signed with the certificate Google Play holds as the app
   signing key (SHA-256 97:91:F9:2E ... E8:FB:B9, compared by hand). The signer of the build already on
   the owner's phone was not read; it was made with the same repository secret.

The release gate in these runs is blocked only by the missing QA record for v0.1.0, as expected. C6 (restore
drill) is NOT_ASSESSED but signed off, so it does not block; its sign-off still says the drill is due before
the release.

