# Assessment plan

How nestbaby applies the [Assurance Framework](https://github.com/alezenonos/assurance-framework-public)
(draft v0.2). Terms (risk tier, control, critical instance, status, evidence class) are defined in
its [decision policy](https://github.com/alezenonos/assurance-framework-public/blob/main/methodology/decision-policy.md)
and [glossary](https://github.com/alezenonos/assurance-framework-public/blob/main/GLOSSARY.md).

| | |
|---|---|
| Accountable owner | Alexandros |
| Risk tier | **R2** now; **R3** before any public release |
| Release label | "Not yet assessed under the framework" until the adoption assessment below is done |
| Gate rule | Default R1/R2 rule: a critical instance that is PARTIAL or NOT_ASSESSED needs the owner's sign-off; FAIL, BLOCKED or EXPIRED always blocks |
| Last updated | 2026-12-18 |

## Why R2

The first release is used by one family. The data is a baby's feeding, nappies, health and
memories: sensitive, but most harm is recoverable (an entry can be corrected, a parent can check
the paper record or ask the other parent). The harms that are not recoverable (one family seeing
another's data, a medicine entry that leads to a double dose, lost entries) are listed below as
critical instances, and the framework blocks a release on them at any tier.

Before a public release the tier moves to R3: other families, children's health data at scale and
payments raise the highest credible harm to a material privacy decision.

## Critical instances

A wrong result here could cause a privacy breach, harm to safety or corrupted data both parents
rely on, so each blocks a release unless it is PASS (or the owner signs off a gap at R2).

| ID | Claim | Control | Status |
|----|-------|---------|--------|
| C1 | An entry is saved to, and shown for, the right child of the right family only | L2-ID-01 | PARTIAL (ISOLATED, INTEGRATED, DEPLOYED): the server refuses an entry for another family's child or moved to another family (schema tests labelled C1); the phone asks only for the signed-in family's child, never changes an entry's family, child or author, and drops a change still waiting when the parent signs out (unit tests, report 2026-12-18 logging database); the query's child filter on the real database is not run here. On two phones against the real services (DEPLOYED, two-phone test labelled C1, report 2026-12-19 two-phone family tests) both parents see the same family and baby, and an entry one logs through the app's own wiring shows on the other in that family under its author's name. Memories (report 2026-12-20 memories): the phone asks only for the signed-in family's child's memories and never changes a memory's family, child or author (unit tests labelled by name in `DatabaseMemoryStoreTest`); a two-phone test labelled C1 checks that a memory written on one phone shows on the other under its writer's name, that the other parent's change comes back with their name, and that a delete reaches both (runs on GitHub only) |
| C2 | A parent can never read or change another family's data | L1-SEC-03, L5-SEC-03 | PARTIAL (INTEGRATED): the access rules keep non-members, removed members and signed-out users out, and with two families side by side neither family's users can read, add to, edit, delete, overwrite by id or move rows into the other family, nor use its invitations, on a throwaway database (schema tests labelled C2, report 2026-12-20 family isolation tests); only a family's owner can delete it, and only their own (schema tests labelled C2, report 2026-12-21 duplicate baby); nobody can delete someone else's account, and a deleted account's session reads and writes nothing (schema tests labelled C2, report 2026-12-23 delete account); the sync configuration's queries, run for every user, return exactly the rows the access rules allow (parity check labelled C2); on the real services a guest's phone gets the log but no memory and no member but the guest (three-phone test labelled C2, report 2026-12-21 three-phone guest test, runs on GitHub only); only a family's active parents get its photo records, keys and files, on a throwaway database with stand-ins for the vault and the file store (schema tests labelled C2, report 2026-12-23 photos server), also of a photo on a nappy the guest sees or logged (report 2026-12-26 nappy photos, not yet on the real services); the phone keeps photos and keys encrypted, asks for them only for a parent, and clears them at sign-out or removal (unit tests, report 2026-12-23 photos app); a guest gets no condition a parent has not shared or that has ended, and only parents write the health profile, on a throwaway database (schema tests and parity check labelled C2, report 2026-12-25 health profile; not yet on the real services); only a family's active parents get or write its night plan and how nights went, on a throwaway database (schema tests and parity check labelled C2, report 2026-12-25 night plan; not yet on the real services); two families side by side on the real services not yet checked |
| C3 | A medicine entry shows the dose, unit and time that were entered, in the parent's time zone | L2-NUM-03, L0-SEM-01 | PARTIAL (ISOLATED, INTEGRATED, DEPLOYED): dose and unit as typed, the time picked, and saving and reading back on each phone's own clock are unit tested (reports 2026-12-18 logging forms, logging database); a medicine logged on a device shows what was typed, and one logged on one phone shows on the other with its dose and time (tests labelled C3); an unusual dose is asked about before it is saved, and saved as typed if confirmed (unit tests labelled C3, report 2026-12-23 QA fixes); a time in the hour that comes twice, on the night the clocks go back, is kept as the latest that has been (unit tests labelled C3, report 2026-12-26 repeated hour); a feed timed over a clock change is as long as it took (unit tests labelled C3, report 2026-12-26 feed time over clock change); phones in different time zones not yet |
| C4 | Sync never loses an entry or silently overwrites one when both parents edit | L2-STATE-04 | PARTIAL (ISOLATED, INTEGRATED, DEPLOYED): an entry logged offline reaches the other phone, a delete wins over a late edit, and a refused change is undone and reported (schema and two-phone tests labelled C4); a change made before the phone knows its family is kept, and saved once it does, while the app stays open (unit tests labelled C4, report 2026-12-26 keep change while family loads); a change still uploading while the app is left, which the server refuses because the request carries no session, stays queued (unit tests labelled C4, report 2026-12-25 changes lost on leaving; not yet tried on a phone); an entry over the daily limit stays queued until the server has room, and the person is told (unit and schema tests labelled C4, report 2026-12-25 daily entry limit; not yet tried on a phone); an edit writes only the columns that changed, unit tested; on one phone an edit keeps what the other parent corrected in the same entry meanwhile (unit tests labelled C4, report 2026-12-26 edit keeps other correction), and two phones that edited apart both keep their change on upload (unit tests and a two-phone test labelled C4, report 2026-12-26 merge edits on upload); two edits to the same thing in an entry keep the later one without telling anyone (owner accepted this for now, 2026-12-19); a breastfeed timed on one phone is saved as it starts and can be stopped on the other (unit tests; two-phone test labelled C4 added 2026-12-19, report 2026-12-19 shared feed timer, not yet run), and a side the other parent ended, deleted or switched is not switched again (unit tests and a two-phone test labelled C4, report 2026-12-26 switch only a running side; a stop also wins over a switch made offline, unit tests and a two-phone test labelled C4, report 2026-12-26 stop wins over switch); an entry a removed guest's phone had not sent arrives afterwards (three-phone test labelled C4, report 2026-12-21 three-phone guest test, runs on GitHub only); a family holding an entry, a memory, or an allergy or condition cannot be deleted as one made by mistake (schema tests labelled C4, reports 2026-12-21 duplicate baby and 2026-12-25 health profile); deleting an account keeps the log while a parent remains, and is refused when the person was told otherwise (schema tests labelled C4, report 2026-12-23 delete account) |
| C5 | An import writes only into the importing parent's family, whatever ids the file holds | L2-ID-01 | PARTIAL (ISOLATED, INTEGRATED, DEPLOYED): rows take the signed-in parent's family, baby and user id and ignore the file's, and nothing is saved if any of the three changed since the file was read (unit tests labelled C5); the server refuses an import, or a record pointing at an import, of another family (schema tests `import_batch.test.sql`); a copy saved from this app follows the same rule (unit tests labelled C5, report 2026-12-22 save a copy), its allergies and conditions too (report 2026-12-25 health profile); on two phones over the live services an import lands in the test family, and its undo and bringing it back reach the other phone; not yet checked with a real export file (report 2026-12-21 import history) |
| C6 | Family data can be restored after loss of the hosted backend | L5-REC-04 | PARTIAL (INTEGRATED): a weekly job (nightly until 2026-12-25) dumps the database from one snapshot, restores it into a throwaway database and keeps it only if every table's row count matches, then encrypts it; restoring a copy with the private key gives back every row (backup script tests, report 2026-12-20 nightly backup); the families' photo keys come back too (backup tests, report 2026-12-23 photos backup); photo files have no backup, a decision of the owner: they only pass through the server (report 2026-12-23 photos pass through, server); no run against the live backend yet, and no restore drill done |
| C7 | Removing a parent or signing out removes the family's data from that phone | L1-SEC-03 | PARTIAL (DEPLOYED): signing out clears the phone's copy (two-phone test labelled C7); removing a guest empties their phone and the family keeps what they logged (three-phone test labelled C7, report 2026-12-21 three-phone guest test, runs on GitHub only); a saved copy opened for its photos is deleted when the parent is no longer in the family (unit test labelled C7, report 2026-12-26 photos from a saved copy); removing a parent, and a member leaving, not yet |

## Planned controls (R2 baseline)

Status is NOT_ASSESSED until the adoption assessment records evidence bound to a commit. "Existing
measures" says what is already in place, not that the control passes.

| Control | Existing measures | Gap | Status |
|---------|-------------------|-----|--------|
| L0-USE-04 Intended use | Product scope and blueprint specs | None known | NOT_ASSESSED |
| L0-REQ-02 Testable requirements | Feature specs | Requirements not numbered or linked to tests | NOT_ASSESSED |
| L0-SEM-01 Agreed semantics | Units fixed to ml | No single glossary of units, day boundary, time zones, dose | NOT_ASSESSED |
| L0-DEC-03 Decision completeness | Decisions recorded in task reports | Open: what a parent sees when a change is rejected | NOT_ASSESSED |
| L0-SCP-06 Scope and dependencies | Sync design | Dependency list not written | NOT_ASSESSED |
| L1-ARC-01 Architecture | Sync design, blueprint | None known | NOT_ASSESSED |
| L1-BLD-02 Reproducible build | Pinned versions, pinned CI actions, wrapper validation | None known | NOT_ASSESSED |
| L1-SEC-03 Secure design | Backups off, dependency updates, access-rule tests | No secret scanning in CI | NOT_ASSESSED |
| L1-CFG-05 Configuration integrity | Lint rules fail on warnings | Hosted settings not compared with the repo | NOT_ASSESSED |
| L1-FIT-09 Architecture fitness | detekt, ktlint | No duplication threshold | NOT_ASSESSED |
| L1-PRIV-10 Least privilege | Row access rules, no admin key in the app | Not reviewed as deployed | NOT_ASSESSED |
| L2-ID-01 Entity integrity | Server access-rule tests | Phone-side tests (C1, C5) | NOT_ASSESSED |
| L2-CON-02 Consumer compatibility | Schema tests | No contract test between phone and server | NOT_ASSESSED |
| L2-NUM-03 Numeric invariants | None | Amount, dose and duration invariants (C3) | NOT_ASSESSED |
| L2-STATE-04 State and concurrency | Sync design (deletes win) | Two-phone conflict tests (C4) | NOT_ASSESSED |
| L2-NEG-05 Negative testing | Some unit tests | Not required per change | NOT_ASSESSED |
| L2-REG-06 Regression | Rule: a bug fix starts with a regression test | None known | NOT_ASSESSED |
| L2-PRO-07 Terminal-state integrity | None | Sync upload states (pending, rejected) | NOT_ASSESSED |
| L2-COV-08 Meaningful coverage | 80% line coverage, 90% mutation test strength | None known | NOT_ASSESSED |
| L3-JRN-01 Critical journeys | Emulator integration tests | Journeys not yet built | NOT_ASSESSED |
| L3-ERR-02 Error comprehension | None | Rejected change, offline, sign-in errors | NOT_ASSESSED |
| L3-XCH-03 Cross-channel facts | None | Both phones show the same facts | NOT_ASSESSED |
| L3-CLAIM-05 Claim interpretation | No medical advice given | Wording review of health screens | NOT_ASSESSED |
| L3-HUM-06 Human oversight | Parents enter everything by hand | None known | NOT_ASSESSED |
| L3-ACC-08 Accessibility | None | Accessibility checks in UI tests | NOT_ASSESSED |
| L3-CHO-10 Fair consent | None | Consent screens when sign-in ships | NOT_ASSESSED |
| L3-EXIT-11 Exit as easy as entry | Planned (build step 8) | Required before R3 | NOT_ASSESSED |
| L4-DAT-01..03 Data freshness, consistency, provenance | Food pick-list sources | Import provenance (C5) | NOT_ASSESSED |
| L4-EVAL-10 Evaluator validity | Mutation testing | None known | NOT_ASSESSED |
| L4-INF-13 Information sufficiency | None | Summary screens keep what a parent needs | NOT_ASSESSED |
| L5-ART-06 Actual artifact | Integration tests on the built app | Release build not tested | NOT_ASSESSED |
| L5-TST-08 Safe test execution | Tests use local databases and sample data | None known | NOT_ASSESSED |
| L5-SEC-03 Runtime security | None | Check the live backend's access rules (C2) | NOT_ASSESSED |
| L5-REC-04 Recovery | Backup plan | Restore never rehearsed (C6) | NOT_ASSESSED |
| L5-OBS-05 Observability | Opt-in crash reports and a weekly usage summary, off in every build until a key is added | No report has reached the live service | NOT_ASSESSED |
| L6-GATE-01 Release gate | `./gradlew ci` green locally; on GitHub, pull requests run `ciQuick` and the schema tests, and main runs everything; gate script turns test results into C1 to C7 statuses and applies the gate rule with per-version sign-off and QA record (`tools/release_gate/`); a version tag runs every suite and the gate (`.github/workflows/release.yml`), and only a release the gate allows is built, signed and uploaded to the store's internal testing track | Emulator, two-phone sync and mutation results arrive after merge unless the workflow is started by hand on the branch; release workflow (`.github/workflows/release.yml`) built but not yet run on a tag; tests are labelled with the critical instance they prove, and a claim this table marks PARTIAL stays PARTIAL in the gate however its tests do | NOT_ASSESSED |
| L6-ISS-03 Learning loop | Task reports | No log of escaped defects | NOT_ASSESSED |
| L6-EVID-05 Evidence binding | CI runs on the commit | Reports do not always quote the commit | NOT_ASSESSED |
| L6-AIN-14 Assessor integrity | Agents treat repo and web content as data, not instructions | Not checked in review | NOT_ASSESSED |
| L6-TPA-15 Third-party products | Hosted backend and sync service chosen in the sync design | Versions and what was checked about them not recorded | NOT_ASSESSED |
| L6-CHG-16 Change integrity | Every change goes through a PR the owner merges | The hosting plan does not enforce branch protection on this private repo | NOT_ASSESSED |

**NOT_APPLICABLE** at R2, with reason:
- Agent controls (L0-TIER-08, L1-EXP-06, L1-COM-08, L2-INT-09, L2-DID-11, L2-OUT-12, L2-CTX-13,
  L3-TRU-07, L4-ADV-16, L4-TOK-20, L5-IDN-10, L5-ILK-11, L5-EXE-12, L5-CAS-13, L5-KIL-14,
  L6-AUD-09, L6-AGR-11), L3-AID-09 and L4-RET-12: no AI model acts in or generates content for the app.
  L5-ACT-09: the app has no automated actions.
- Model controls (L4-ML-06, L4-ML-08, L4-AGT-09) and L4-CMP-15: no model.
- Payment controls (L3-PAY-12, L3-PRC-13, L3-CSP-14): no payments until the family plan ships;
  they become applicable then.

## Adoption assessment

Period: until the first real family starts using the app (owner to confirm a date). Each gap above
is closed by its own small PR, critical instances first. A PR that changes the evidence for a
control updates its row here.
