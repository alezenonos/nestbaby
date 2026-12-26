# Report: A photo on a dirty nappy, for the doctor

| | |
|---|---|
| Date created | 2026-12-26 |
| Last edited | 2026-12-26 |
| Author | Claude (Claude Code) |
| Human partner | alezenonos |
| Status | In progress: built; the live migration and a try on a real phone are still to do |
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

- Database: `20261226010000_nappy_photo.sql` and `supabase/tests/nappy_photo.test.sql`. Not applied live.
- Photos (`photos/`): a photo goes to a memory or a nappy by the same path; the camera's file (`CameraPhotos`); which
  nappies have a photo and when to ask about old ones (`NappyPhotos`).
- Screens: the nappy form, "Add a photo", the nappy's own screen, the mark, row and question on the Timeline, and the
  list for the doctor.
- Words: saving a copy and signing out say that nappy photos are not in a copy; the message for a photo the server
  refuses covers a nappy too; the privacy policy and README.

## Verification / evidence

VERIFICATION

## Outstanding / next steps

- **Live migration, with the owner's yes, before any app with this change is installed**: such an app names `entry_id`
  whenever it adds a photo, on a memory too. The two-phone test on `main` needs it as well.
- **Both phones update before a nappy photo is added.** An older app fails to read a photo that is not on a memory, and
  then shows no photos until it is updated.
- Try on a real phone: does its camera leave a copy in the gallery? Then: the other phone, a guest's phone, no signal.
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
