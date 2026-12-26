# nestbaby

[![CI](https://github.com/alezenonos/nestbaby/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/alezenonos/nestbaby/actions/workflows/ci.yml)
![Platform: Android 8.0+](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84)
![Status: early development](https://img.shields.io/badge/status-early%20development-orange)

A baby log for both parents. Each parent records feeds, nappies, medicine and the family's
memories on their own phone, and both see the same baby's timeline, online or offline.

- [What it does](#what-it-does)
- [Status](#status)
- [Privacy](#privacy)
- [Getting started](#getting-started)
- [Checks](#checks)
- [Project layout](#project-layout)
- [Contributing](#contributing)
- [Licence](#licence)

## What it does

The first release covers, in priority order:

| Area | What a parent can log |
|---|---|
| Feeding | Bottle (amount, and which milk: a formula by its whole name, expressed, cow's or goat's milk, or oat drink), breastfeeding (side and duration), timed live or entered afterwards, and solids (the food, with an optional rough size or weight, and how each food went down) |
| Nappies | Wet, dirty, both or dry, with a rash flag and a note; a dirty one can also have a texture, a colour and one photo to show the doctor |
| Health | Medicine and dose, temperature, vaccines, and growth (weight, length and head size, with a line by age over the published percentile curves) |
| Memories | Free-form moments: a first smile, a first word, any family moment, with up to three photos each, kept as an album by month with the baby's age, and an optional festive touch; printed one to a page, saved as a PDF, or made into files for a print studio; after the first birthday, one page with the first year's numbers and a photo |
| Family | One account per parent, one shared baby, and a timeline that shows who logged what |
| Offline use | Every entry is saved on the phone first and syncs when there is a connection |
| History from another app | Bring in another baby app's export file: a summary first, no duplicates when a file is brought in again, and an undo (right after signing up, or on the Family tab, for parents) |
| Reminders | Feed and nappy reminders, and a "forgot to log?" question after a long gap, chosen on each phone, with quiet hours (Family tab, Reminders) |
| Dark screen | A dim, warm look for night feeds: the phone's own choice, always, never, or between hours a parent picks, on each phone (Family tab, Screen) |
| Night plan | Who gets up at night and what to do first, agreed by day and shared by both parents. Ready-made plans for the baby's age, from published guidance, which parents can change; no health professional has checked them. From 22:00 to 07:00 the app opens on one picture, one instruction and one large button; the parent who is off is told to sleep and their reminders wait; Today asks once in the morning how the night was (Family tab, Night plan) |

The full scope, including what nestbaby will not do, is in
[the product scope](docs/superpowers/specs/2026-12-18-product-scope.md), and the build order is in
[the app blueprint](docs/superpowers/specs/2026-12-18-app-blueprint.md).

## Status

Early development; there is no release yet. The app is a clickable draft: Today, Timeline,
Memories and Family tabs, a breastfeed timer, and forms for breastfeeds, bottles, solids, nappies,
medicine, temperature, vaccines and growth. Today shows large how long ago the last feed was and how much, over the day's
counts, with quietly under them how many feeds, millilitres and nappies there were by the same time yesterday (nothing
for a kind not logged at all that day); the + on each of its cards opens a short sheet with only that card's kinds, and the one on Memories the
memory form. Once something was measured, a Growth card on Today opens a
line of each measure by age. The + sheet opens on the three kinds the family logged most, each saying what
was last logged: one tap saves a bottle in a usual amount or a nappy, with Undo, or starts the timer on a
side. "Choose" switches off what a parent does not track, on their phone only. Tapping an entry opens it to see who logged it and who last
changed it, and to edit or delete it. Every form takes the day as well as the time, so an entry can be added
for an earlier day; an unusually large or small medicine dose is asked about before it is saved, and a
measurement or vaccine from before the birth is refused. Without backend settings it runs over sample data held in
memory: nothing is saved between runs. A build with backend settings opens on a welcome screen
instead: create an account, confirm the email, sign in or reset a password, or continue with Google where
the build has a Google client ID. A signed-in parent then
creates the baby's profile, fills it in from another app's export file (whose records then come in too), or
joins with an invite code, and the Family tab shows the real parents
and baby, makes invite codes, shows the owner whether a code still works (and cancels it), and
signs out. The owner can also invite a guest (a grandparent, a day carer), saying who they are or
leaving that to the guest, who is then asked when joining. A parent is told when someone new joins
the family, and for a guest who they are. A guest sees Today, Timeline and Family only: no Memories
tab, no memory in the + sheet, "Family" instead of other people's names, and Edit and Delete only
on what they logged. A parent or guest can leave the family, and the owner can remove anyone else;
what they logged stays. An owner alone in a family with nothing logged can delete it, for example to
join the family the other parent made for the same baby. A parent can
correct the baby's name and birth date by tapping the baby on the Family tab, and keep the baby's health
profile there: allergies with what to do, and conditions with a care note (which cream, when). Guests get the
allergies unless a parent turns that off, and a condition only while it is current and a parent shares it: both are on a guest's Today, which says "Ask the
parents" rather than that there are no allergies. While a condition has a cream, Today shows its care note with a
"Cream applied" button and an Undo, for parents too. The solids and medicine forms name the allergies at the top.
When a parent notes a reaction to a food, the app asks whether to add it to the allergies; it adds nothing
by itself and gives no advice.
The profile also takes the due date of a baby born early: for one born before 37 weeks the growth curves then count
from it for one year, or two if born before 32 weeks, with a note that no health professional has checked this.
Anyone in the family can change
their own name by tapping it there, and delete their account from the bottom of it: the log
stays while another parent remains, who then becomes the owner, and goes with the only parent's account.
Leaving waits until the phone has uploaded what it logged, and the server still accepts what a
removed member's phone had not sent, if it happened while they were a member. What a parent
in a family logs is
saved in the phone's synced database and reaches the other parent's phone; each phone shows times
on its own clock, and on the night the clocks go back a time that comes twice is the latest that has been. When both parents change the same entry, also while
one of them has no signal, both changes stay, unless they changed the same thing: then the later one counts.
A breastfeed being timed counts the time that
passes, whatever the clock does, and is saved as it starts, so it keeps running when the app
closes and shows on both phones, where either parent can switch side, stop or discard it, and what one
has ended the other cannot switch, even without signal: the stop wins; after an
hour its card asks "Still feeding?". A parent writes a memory (a title, a date no later than today
and an optional note) from the Memories tab or the + sheet, opens it to see who wrote it and who last
changed it, and edits or deletes it; the Memories tab shows them as an album, month by month, with how old the baby
was. While a new memory has no title, the form offers a few ideas for one, such as a new nappy size; once a size is
saved, the next idea is the size after it. A memory can carry a festive touch (birthday, Christmas, Easter or summer), a
decoration above its photo: the form suggests one by the date and adds nothing by itself, and the Family tab says which
are suggested and which Easter the family keeps; memories are saved and synced like entries, and the draft without
backend settings keeps its sample memories, without photos. A memory has one main photo and up to two more, picked with
the phone's own photo picker: the first shows whole in the album, on the memory's page and on its form, and a tap opens one
full screen. Photos are kept at the size the camera took them, up to 6,000 pixels on the longer side, so that they print sharp. The server holds the limit of three too, and at most 50 MB of a family's photos at once: the rest wait on the phone. A photo added without signal shows at once and says "Waiting to upload". The server only passes photos
to the other parent's phone, so one that is on neither the phone nor the server says how a saved copy brings it back,
signing out warns first, and a card above the memories, once a week at most, says when new photos are in no saved copy. A dirty nappy can have one photo, taken with the phone's camera or picked, for the parents
only: it stays covered in the log until a tap, a list under the Timeline's Nappies shows them all for the doctor, and after
30 days the app asks whether they can go. They are left out of a saved copy. Red, black (after the first three days) and
pale say to call the doctor. If the phone cannot save a change (its storage is full, say, or it is still finding the family), the app says so, keeps the
change while it is open and tries again; signing out counts it among the changes that would be lost. A guest logs and sees the log, but the server gives them
no memories and no other member's name; a family has at most two parents. To stop abuse, the server takes at most
500 new entries a day from a family, and 50,000 imported ones: an entry counts for the day it happened, so days logged
without signal can arrive together. One over the limit stays on the phone, is sent when there is room again, and Today
says so meanwhile.

Underneath the screens:

- The sign-in and sync layer (`sync/`) is in place and proved by a two-phone test against the real
  backend; a three-phone test there follows a guest joining, logging and being removed.
- The backend schema, its access rules and the sync filter have their own tests (`supabase/`,
  `powersync/`).
- Bringing in history (`importing/`): a parent picks the other app's export file, sees how many records
  are new, already here or left out and why, and confirms. A new record that looks like
  one already in the log (the same kind, at most 15 minutes apart, such as a feed logged in both apps) is shown next to
  it and left out, unless the parent unticks it. The file is read on the phone and its records
  are saved in one step under one import, then sync like any other. Records already here are never
  changed; a bottle of both milks counts as one feed, and two bottles at one time as two; undoing an import hides its records on every phone, and bringing it back, or bringing the same
  file in again, shows them again. Entries say "Another app" instead of a name; memories say nothing about it. Sleep
  is not brought in yet. The file holds only the names of photos: a parent then chooses the folder they saved
  the photos in, and each goes to the memory that names it. Photos already here are skipped. The screen lists the
  memories still missing a photo, and says where photos go when a parent chooses a picture as the file.
- Photos (`photos/`): the phone draws a picked picture again in two sizes, which drops the place it was
  taken, encrypts both and keeps them on the phone. The file store only passes them on: they upload, while the app is open,
  once the family has another parent, whose phone fetches them by itself. When both phones have said that they have a
  photo, an hourly clean-up on the server removes its files (`supabase/functions/clear-photos/`). The family's key comes
  from the server, so whoever runs it could open a photo on its way.
  A photo is on a memory or on a dirty nappy, by the same path; the camera writes into the app's cache, through a file
  provider and without the camera permission, and that file is deleted once the photo is saved.
- Saving a copy (`exporting/`): a parent saves the whole log as one zip file (tables of entries,
  memories, and allergies and conditions that open in a spreadsheet, and the memories' photos) wherever the phone's save screen can put it. The file is not
  encrypted, which the app says first. Bringing in history reads it back: what is still here stays,
  what is gone returns. Its photos come back in a second step from the same file, which the app opens itself. The
  same step brings photos back to a phone that lost them, such as a new one. While it runs, the file and one photo
  at a time are in the app's own cache, not encrypted, and are deleted at the end. A photo that could not be fetched is left out of the copy, and the app says how many.
- The milk and food lists (`feeding/`) are on the bottle and solids forms, each under a search that stays in
  place. It finds whole names, such as a formula's brand and variation together, and forgives a wrong letter or
  two. A name that isn't there can be added; it is remembered from the family's own entries and offered first
  next time, on both phones. A food typed close to one already there is asked about on Save. A new bottle starts
  on the last amount and milk logged, the amount can be typed as well as stepped, and a meal takes several foods.

Design documents live in [`docs/superpowers/specs/`](docs/superpowers/specs/), how the work is
assured in [`docs/assurance/`](docs/assurance/), and every piece of work leaves a report in
[`docs/reports/`](docs/reports/).

## Privacy

nestbaby holds a family's private records, so the defaults are strict:

- Android backups and device-to-device transfers are off (`android:allowBackup="false"` and the
  rule files in `app/src/main/res/xml/`).
- The backend runs in the EU, and its access rules let each parent read only their own family's
  records.
- The backend database is copied once a week, checked by a test restore, encrypted for the owner's
  key and kept in EU storage that refuses deletes for 30 days
  ([setup and restore](docs/runbooks/restore-from-backup.md)).
- Crash reports and a weekly usage summary (`reports/`) are off until a parent switches them on, never carry
  names, notes, photos or what was logged, and can be read on the phone as they were sent
  ([design](docs/superpowers/specs/2026-12-23-private-reports-design.md)). Guests are never asked. A build
  without a reports key has none of it ([turning it on](docs/runbooks/turn-on-reports.md)).
- Real family data, exports and keys are never committed. Tests use made-up data, and the backend
  settings stay outside the repository (see [Build and run](#build-and-run)).

What the app keeps and why is in the [privacy policy](docs/legal/privacy-policy.md); the rules for using it
are in the [terms](docs/legal/terms.md); [deleting an account](docs/legal/delete-account.md) has its own page. Creating an account links to both and asks for consent to keep
health information.

To report a security problem, see [SECURITY.md](SECURITY.md).

## Getting started

### Requirements

- JDK 21. The build declares a Java 21 toolchain, so Gradle uses an installed JDK 21 even when
  another JDK runs Gradle itself.
- Android SDK platform 37.1 and build-tools 36.0.0. The Android Gradle plugin downloads what is
  missing, as long as the SDK licences are accepted.
- The SDK location, in one of two ways: export `ANDROID_HOME`, or create `local.properties` with
  `sdk.dir=/path/to/Android/sdk` (Android Studio writes this file when it opens the project).
  Without it the build fails with `SDK location not found`.

### Build and run

Open the project in Android Studio and run the `app` configuration, or use the command line:

```bash
./gradlew assembleDebug    # builds app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug     # installs it on a connected device or emulator
```

To sign in and sync, the build needs the backend's address, its publishable key and the sync
service's address. Put them in `~/.gradle/gradle.properties` (never in the repo) as
`nestbaby.supabaseUrl`, `nestbaby.supabasePublishableKey` and `nestbaby.powersyncUrl`, or set the
environment variables `NESTBABY_SUPABASE_URL`, `NESTBABY_SUPABASE_PUBLISHABLE_KEY` and
`NESTBABY_POWERSYNC_URL`. Without them the app builds and opens straight on the draft over sample data.
`nestbaby.reportsKey` (or `NESTBABY_REPORTS_KEY`) is optional and adds crash reports and usage summaries.
`nestbaby.googleWebClientId` (or `NESTBABY_GOOGLE_WEB_CLIENT_ID`) is optional and adds "Continue with Google";
[the runbook](docs/runbooks/turn-on-google-sign-in.md) has the set-up.

The app needs Android 8.0 (API 26) or later.

## Checks

`./gradlew ci` runs every Gradle check below in one go; run it before every push. To keep
pull-request checks fast, GitHub runs the lighter `ciQuick` and the schema tests on pull requests,
and the full `ci`, the schema tests, the emulator tests and the two-phone sync test on every push
to `main`. To run the full set on a branch
before merging, start the CI workflow by hand (Actions > CI > Run workflow).

`scripts/local-ci.sh` runs the same suites one by one on your machine, skips with a reason any it
cannot run there (no Postgres, no KVM, live services), and posts the results as one comment on the
branch's pull request: 🟢 passed, 🔴 failed, 🟠 skipped. Each run updates that comment, which names
the commit and says it is a local run, not GitHub CI. `--no-post` only prints the table. On a Mac it
runs the screenshot tests in Linux through Docker (see below), and it runs the emulator tests with
blank backend settings, as CI does, so your own `gradle.properties` cannot point them at the real
backend.

| Command | What it checks |
|---|---|
| `./gradlew ci` | Every Gradle check below. GitHub Actions runs it on every push to `main` |
| `./gradlew ciQuick` | `ci` without mutation testing. GitHub Actions runs it on every pull request |
| `./gradlew :app:ktlintCheck` | Kotlin style, with ktlint |
| `./gradlew :app:ktlintFormat` | Fixes the style problems ktlint can fix |
| `./gradlew :app:detektMain :app:detektTest` | Code smells and complexity, with detekt (overrides in `config/detekt/detekt.yml`) |
| `./gradlew :app:lintDebug` | Android Lint; any warning fails the build |
| `./gradlew :app:testDebugUnitTest` | Unit tests (JUnit 5) |
| `./gradlew :app:koverVerifyDebug` | Fails if unit tests cover under 80% of non-UI lines (`:app:koverHtmlReportDebug` shows the gaps) |
| `./gradlew :app:pitestDebug` | Mutation testing: makes small changes to non-UI code and fails if the unit tests catch under 90% of them (report in `app/build/reports/pitest/debug/`) |
| `./gradlew :app:testDebugScreenshotTestDefaultTestSuite` | Screenshot regression tests: renders each `@PreviewTest` in `app/src/screenshotTest/` and compares it with the committed reference image |
| `./gradlew :app:updateDebugScreenshotTestDefaultTestSuite` | Re-records the reference images after an intended visual change; review the new PNGs in the diff. The references are drawn on Linux, as CI draws them: on a Mac use `scripts/linux-screenshots.sh record` instead, since macOS draws text slightly differently and CI would fail |
| `scripts/linux-screenshots.sh [check\|record]` | Runs the screenshot tests, or records the references, in an x86 Linux Docker image (`scripts/linux-screenshots/Dockerfile`) that matches CI. Needs Docker running; the first run takes about 20 minutes on an Apple-silicon Mac |
| `./gradlew :app:assembleDebug` | The debug build |
| `supabase/tests/run.sh` | Backend schema tests: for each test file, applies the migrations to a fresh throwaway database on a local Postgres and checks the access rules, including that two families cannot reach each other's data and what a guest can and cannot do; then checks that the sync configuration hands each user exactly the rows the access rules let them read (`sync_parity.py`). Not part of `ci`: CI runs it as a separate job. Needs Postgres client tools, Python 3 and a server you can create databases and roles on |
| `supabase/backup/test.sh` | Tests of the weekly backup script (`supabase/backup/backup.sh`): a backup comes out encrypted, restores to the same rows, and fails without a key, without a database (never showing the connection string), or when its test restore comes back short. Uses a post-quantum key. Not part of `ci`: CI runs it in the schema tests job. Needs a local Postgres, its client tools and `age` 1.3 or newer |
| `supabase/backup/check-photos.test.sh` | Tests of the weekly check that photos only pass through the server (`supabase/backup/check-photos.sh`): it reports files that should have left, files without a record, and lost keys. Not part of `ci`: CI runs it in the schema tests job. Needs a local Postgres |
| `node --test supabase/functions/clear-photos/clear.test.mjs` | Tests of the hourly clean-up of photo files (`supabase/functions/clear-photos/`). Which files go is decided, and tested, in the database. Not part of `ci`: CI runs it in the schema tests job. Needs Node 20 or newer |
| `python3 -m unittest discover -s tools/release_gate` | Tests of the release gate scripts (`tools/release_gate/`): `gate.py` decides from a release run's test results whether a version may ship. Not part of `ci`: CI runs it as a separate job. Needs Python 3 |
| `./gradlew :app:pixel6Api36DebugAndroidTest` | Integration tests in `app/src/androidTest/`, on an emulator Gradle creates and boots itself. Not part of `ci`: CI runs it as a separate job on pushes to `main` and hand-started runs. Needs hardware virtualisation (KVM on Linux). Skips the two-phone sync test |
| `./gradlew :app:pixel6Api36DebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.package=com.alezenonos.nestbaby.sync.e2e -Pandroid.testInstrumentationRunnerArguments.notPackage=com.alezenonos.nestbaby.none` plus the test-account arguments | Two-phone sync test and three-phone guest test against the real backend and sync service. Need the backend settings above and three confirmed test accounts, the third in no family, passed as `-Pandroid.testInstrumentationRunnerArguments.syncTestEmailA=...` (and `syncTestPasswordA`, `syncTestEmailB`, `syncTestPasswordB`, `syncTestEmailC`, `syncTestPasswordC`). CI runs it as the `sync-e2e` job on pushes to `main` and hand-started runs when the repository secrets are set, and skips it with a warning when they are not |

### Manual QA against the real backend

Manual QA on an emulator or phone uses its own account and family ("QA baby"), never the three test
accounts above. Those belong to the automated tests: A and B share the "Test baby" family the tests
write to, and the third must stay in no family, or the guest test fails. Creating or joining a family
with it, or doing manual QA in "Test baby", breaks the tests or mixes their entries into what you see.
Delete what a QA session logs when it ends.

## Releasing

A release goes through the release gate. Before tagging, commit the version's QA record (and, if
needed, the owner's sign-off for gaps) in `docs/releases/`; the formats are in its README. Then
push a tag such as `v0.1.0`. The Release workflow (`.github/workflows/release.yml`) runs every
suite on that commit, nothing skipped, and its last job decides: the run page shows the evidence
report and the job fails if the release is blocked. In a run started by hand, a version whose only
gap is its QA record shows "Waiting for your check" instead of a failure; nothing is built for
Google Play until the record exists. One of the suites updates the previous version to this one on an emulator
(`scripts/update-test.sh`) and checks that entries, photos and changes not sent yet are all still there. To check a branch without tagging it, start
the workflow by hand (Actions > Release > Run workflow) with the version it would be.

When the gate allows the release, the workflow builds the app bundle, signs it with the upload
key and keeps it on the run page; a tag also uploads it to Google Play's internal testing track.
A run started by hand never uploads; it also keeps an installable test build (`app-test-build`, signed
with the upload key) on the run page whatever the gate decides, so the candidate can go through QA
before its QA record is written. The repository secrets it needs: `UPLOAD_KEYSTORE_BASE64`
(the upload key file, base64), `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS`,
`UPLOAD_KEY_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON` (tags only) and the three backend settings.
Play takes the very first upload only by hand: start the workflow by hand, download
`app-release-bundle` from the run page and upload it in Play Console. To build a signed bundle
locally, set the `nestbaby.uploadKeystore`, `nestbaby.uploadKeystorePassword`,
`nestbaby.uploadKeyAlias` and `nestbaby.uploadKeyPassword` Gradle properties and run
`./gradlew :app:bundleRelease`.

## Project layout

```
app/                       The Android application module
  src/main/                Manifest, resources and Kotlin sources
  src/test/                Unit tests
  src/androidTest/         Integration tests (run on a device or emulator)
  src/screenshotTest/      Screenshot tests (@PreviewTest composables)
  src/screenshotTestDefaultDebug/reference/  Reference images for them
config/detekt/             detekt rule overrides
gradle/libs.versions.toml  Every dependency and plugin version
build.gradle.kts           Root build file; defines the ci and ciQuick tasks
settings.gradle.kts        Modules and repositories
.editorconfig              ktlint settings
.github/                   CI workflow, Dependabot, code owners, issue and pull request templates
supabase/migrations/       Backend database schema, applied in file-name order
supabase/tests/            Backend schema tests (run.sh)
supabase/backup/           Weekly backup script and its tests
scripts/local-ci.sh        Runs every suite locally and posts the results on the pull request
scripts/linux-screenshots.sh  Screenshot tests in Linux through Docker, as CI renders them
powersync/sync-config.yaml Which rows each signed-in phone downloads
tools/release_gate/        Release gate scripts (gate.py, results.py) and their tests
docs/releases/             Per-version sign-offs and QA records the release gate reads
docs/superpowers/          Design documents and plans
docs/assurance/            How the work is assured: risk tier, controls and their status
docs/reports/              One report per task
docs/runbooks/             Step-by-step operations (backup setup and restore, deleting an account by request)
CLAUDE.md                  Conventions for coding agents
CONTRIBUTING.md            How to contribute
SECURITY.md                How to report a security problem
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md): one branch per focused change, `./gradlew ci` green, a task
report, and the pull request template filled in. Bugs and ideas go in
[issues](https://github.com/alezenonos/nestbaby/issues/new/choose).

## Licence

No licence has been chosen yet, so all rights are reserved by the author: the code is public to
read, but not to copy, change or redistribute without permission.
