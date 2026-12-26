# Report: A photo on a dirty nappy, for the doctor

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | In progress: built; live migration done; a try on a real phone is still to do |
| Related | branch `claude/project-thread-ywro04`; [design](../superpowers/specs/2026-12-26-nappy-photos-design.md) |

## Task

"Do we have an option to take a photo or upload a photo alongside a dirty nappy? Might be useful to remember especially
when talking to the doctor in case something weird was spotted." The owner saw sketches and chose "Build it as drawn".
Goal: a parent can add one photo to a dirty nappy and find it again at the appointment, and nobody else ever meets it.

## Context

Photos could only be on memories. They are encrypted on the phone, pass through the server, and leave it once both
parents have them. Guests see the log, so a nappy photo must not reach them through it.

## Decisions

| Decision | Options | Chosen | Why | Decided by |
|----------|---------|--------|-----|------------|
| What to build | As drawn, or less | As drawn, after the full test build | Sketches were clear | Owner |
| Where the record goes | A second table; `photo` with a second owner column | `photo.entry_id`, exactly one of it and `memory_id` | One set of access rules, keys, clean-up and sync filter to keep right | Agent |
| Taking the photo | A camera inside the app; the phone's own camera app | The phone's own, writing into the app's cache | No camera permission and little code. Some camera apps may keep a copy, so it needs a try on a real phone | Agent |
| Black in the first days | Sources give no exact day | No note on the first three days of life | One hospital's chart: black on day 1, lighter green on days 2 to 3, yellow on days 4 to 5. No doctor has checked it | Agent, for the owner to confirm |
| "30 days old" | The photo's age; the nappy's | The nappy's | It is what the parent sees on the list | Agent |
| Who is asked about old photos | Shared answer; each phone | Each phone | Nothing more to sync; a delete by either parent removes it for both | Agent |
| Deleting only the photo | At once; after a question | After a question | It cannot be brought back, not even from a saved copy | Agent |
| Colour "Grey" | Keep; rename | Shown as "Pale or grey", stored as before | Pale is the word that matters to a doctor. Existing entries and import files still read | Owner (in the sketch) |

## What was done

- Database: `20261226010000_nappy_photo.sql` and `supabase/tests/nappy_photo.test.sql`, `nappy_photo_race.test.sql`.
  Live since 2026-12-26 07:42 UTC, with the owner's yes.
- Photos (`photos/`): a photo goes to a memory or a nappy by the same path; the camera's file (`CameraPhotos`); which
  nappies have a photo and when to ask about old ones (`NappyPhotos`).
- Screens: the nappy form, "Add a photo", the nappy's own screen, the mark, row and question on the Timeline, and the
  list for the doctor.
- Words: saving a copy and signing out say that nappy photos are not in a copy; the message for a photo the server
  refuses covers a nappy too; the privacy policy and README.

## Verification / evidence

| Claim | Command or check | Expected (from spec, not code) | Actual | Evidence class | Status |
|-------|------------------|--------------------------------|--------|----------------|--------|
| One photo on a nappy, for parents only, gone with the nappy or once it is not dirty | `nappy_photo.test.sql`, seen failing without the migration, in full `supabase/tests/run.sh` | the design's rules, with two parents, a guest and another family | as expected | ISOLATED | PASS |
| No photo is left on a nappy corrected at the same moment as the photo is added | `nappy_photo_race.test.sql`, seen failing first | none, whichever comes first | none | ISOLATED | PASS |
| A photo on a memory works as before | the existing schema and unit tests | as before | as expected | ISOLATED | PASS |
| A photo goes to its nappy; a camera's file is deleted once saved or given up; a signed-out phone keeps none | `SavedPhotosFlowTest`, `NappyPhotosTest`, `CameraPhotosTest`, `FamilyPhotosTest` | the design's rules | as expected | ISOLATED | PASS |
| The call-the-doctor note shows for red, black after day 3, and pale or grey only | `ColourAdviceTest` | the colours in the sources below | as expected; no doctor has checked it | ISOLATED | PARTIAL |
| The new screens look as sketched | `NappyPhotoScreenshotTest`, each picture looked at | the approved sketch | as expected | ISOLATED | PASS |
| The app asks for no camera permission | the merged manifest | none | none | STATIC | PASS |
| At least 80% of non-UI lines run; 90% of mutations make a test fail | `:app:koverVerifyDebug`, `:app:pitestDebug` | 80%; 90% | 81.3% of lines; test strength 90% | ISOLATED | PASS |
| The camera's file opens on Android; the forms work on a device | `CameraPhotosTest` and `QuickLoggingTest`, emulator on GitHub, [run 51888124039](https://github.com/alezenonos/nestbaby/actions/runs/51888124039) | pass | passed | INTEGRATED | PASS |
| The other parent's phone gets the photo, through the real services | `TwoPhoneSyncTest`, failed before the live migration, run again after it: [run 51917088029](https://github.com/alezenonos/nestbaby/actions/runs/51917088029) | pass | passed | INTEGRATED | PASS |
| No nappy photo stays in the live test family, also after a stopped run | `test_clear_test_nappies.py`, against a stand-in for the backend; a count on the live database, 2026-12-26 09:01 UTC | only the test's own nappies are deleted; 0 | as expected; 0 | ISOLATED | PARTIAL: not yet seen deleting one from the live family |
| A photo taken in the app is not in the phone's gallery | by hand on a phone | not there | not run | DEPLOYED | NOT_ASSESSED |

Not in order: most Kotlin tests were written with the code, not seen failing before it. The mutation run is the check
that they notice a fault. The later fixes to the server rule were test first.

A code review of the diff found four faults, now fixed or written down: a guest's correction left the photo on a nappy
that was not dirty (now a server rule); a photo taken without the family's key was lost (now asked for before the
camera opens); a refused second photo did not say what became of it (now it does); an older app closes on a nappy
photo (see the order of release below). The review on the pull request found a fifth: a photo added at the moment of such a
correction could stay (now one waits for the other).

## Outstanding / next steps

- Done, 2026-12-26: the migration is live. It had to come first: without the `entry_id` column, the first photo added in
  this version holds back every later change from that phone (seen in the two-phone test).
- **Both phones update before a nappy photo is added.** An older app cannot read a photo that is not on a memory: it
  closes, at every start, until it is updated. Nothing in the app prevents this; today one phone has it.
- The two-phone test puts a nappy photo in the live test family, and the release's update test starts an older app there.
  `scripts/clear-test-nappies.sh` deletes what a stopped run left: after every two-phone run and before the update test.
- Try on a real phone: does its camera leave a copy in the gallery? Then: the other phone, a guest's phone, no signal.
- When the phone's storage is full, the nappy is kept and tried again, but its photo is not.
- The policy's "Last updated" date and `POLICY_VERSION` change together on the day this ships.
- Whether black should stay quiet for longer than three days: ask a doctor.

## References

- Android's advice on [taking photos with the camera app](https://developer.android.com/media/camera/camera-deprecated/photobasics)
  and on [granting access to the file](https://developer.android.com/about/versions/17/behavior-changes-all).
- Colours: [American Academy of Pediatrics](https://www.healthychildren.org/english/ages-stages/baby/pages/the-many-colors-of-poop.aspx),
  [Pregnancy, Birth and Baby](https://www.pregnancybirthbaby.org.au/amp/article/baby-poo-guide),
  [Somerset NHS Foundation Trust](https://www.somersetft.nhs.uk/maternity-new/maternity/after-your-babys-birth/for-baby/newborn-stools-and-urine/).

## Change log

- 2026-12-26: created.
