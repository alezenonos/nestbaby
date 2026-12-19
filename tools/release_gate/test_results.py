"""Tests for the results summariser used by the release workflow.

Expected values come from the release gate design: each job hands the gate only test names and
outcomes, and a job's own failure (lint, mutation, setup) must reach the gate as a failed test.
"""

import tempfile
import unittest
from pathlib import Path

import gate
import results

PASSWORD_XML = """<?xml version="1.0"?>
<testsuite name="TwoPhoneSyncTest">
  <properties><property name="syncTestPasswordA" value="hunter2"/></properties>
  <testcase name="C4_both_phones_see_the_entry" classname="e2e.TwoPhoneSyncTest"/>
  <testcase name="C4_edit_is_not_lost" classname="e2e.TwoPhoneSyncTest">
    <failure message="password hunter2 rejected">stack mentioning hunter2</failure>
  </testcase>
  <system-out>logged in with hunter2</system-out>
</testsuite>
"""


PSQL_LOG = """psql:/w/sync_proof_schema.test.sql:70: NOTICE:  ok: the sync role can replicate
psql:/w/sync_proof_schema.test.sql:201: NOTICE:  ok: C2 a non-member sees no family data
some other output line
psql:/w/sync_proof_schema.test.sql:205: ERROR:  FAILED: C2 a non-member cannot log into the family (got 23503 boom, expected 42501)
CONTEXT:  PL/pgSQL function tests.fails_with(text,text,text) line 11 at RAISE
"""


class PsqlLog(unittest.TestCase):
    def test_each_ok_notice_is_a_passed_test_and_a_failure_a_failed_one(self):
        self.assertEqual(
            [(c.name, c.classname, c.outcome) for c in results.read_psql_log(PSQL_LOG)],
            [("the sync role can replicate", "schema", "passed"),
             ("C2 a non-member sees no family data", "schema", "passed"),
             ("C2 a non-member cannot log into the family", "schema", "failed")])

    def test_a_check_that_succeeded_when_it_should_fail(self):
        log = "ERROR:  FAILED: C2 a removed member cannot write (statement succeeded)\n"
        self.assertEqual([(c.name, c.outcome) for c in results.read_psql_log(log)],
                         [("C2 a removed member cannot write", "failed")])

    def test_main_reads_a_psql_log(self):
        with tempfile.TemporaryDirectory() as tmp:
            log = Path(tmp) / "schema.log"
            log.write_text(PSQL_LOG)
            out = Path(tmp) / "out" / "results.xml"
            code = results.main(["--from-psql-log", str(log), "--step-name", "schema tests",
                                 "--step-outcome", "failure", "--out", str(out)])
            self.assertEqual(code, 0)
            cases = gate.read_suite("s", "INTEGRATED", out.parent).cases
            self.assertEqual([c.outcome for c in cases], ["passed", "passed", "failed", "failed"])


class Summarise(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.out = self.root / "out" / "results.xml"

    def tearDown(self):
        self._tmp.cleanup()

    def cases(self):
        return [(c.name, c.classname, c.outcome)
                for c in gate.read_suite("s", "ISOLATED", self.out.parent).cases]

    def test_keeps_only_names_classnames_and_outcomes(self):
        source = self.root / "raw"
        source.mkdir()
        (source / "TEST-a.xml").write_text(PASSWORD_XML)
        results.summarise(source, self.out, None)
        self.assertEqual(self.cases(), [
            ("C4_both_phones_see_the_entry", "e2e.TwoPhoneSyncTest", "passed"),
            ("C4_edit_is_not_lost", "e2e.TwoPhoneSyncTest", "failed"),
        ])
        self.assertNotIn("hunter2", self.out.read_text())

    def test_a_results_folder_with_no_tests_is_a_failed_test(self):
        # A wrong path or a filter matching nothing must not pass as a suite that ran.
        results.summarise(self.root / "nothing-here", self.out, ("sync test", "success"))
        self.assertEqual(self.cases(), [
            ("no test ran", "job step", "failed"),
            ("sync test", "job step", "passed"),
        ])

    def test_results_where_every_test_was_skipped_are_a_failed_test(self):
        source = self.root / "raw"
        source.mkdir()
        (source / "r.xml").write_text(
            '<testsuite><testcase name="a" classname="T"><skipped/></testcase></testsuite>')
        results.summarise(source, self.out, ("emulator tests", "success"))
        self.assertEqual(self.cases(), [
            ("a", "T", "skipped"),
            ("no test ran", "job step", "failed"),
            ("emulator tests", "job step", "passed"),
        ])

    def test_a_successful_step_is_a_passed_test(self):
        results.summarise(None, self.out, ("./gradlew ci", "success"))
        self.assertEqual(self.cases(), [("./gradlew ci", "job step", "passed")])

    def test_a_failed_or_cancelled_step_is_a_failed_test(self):
        for outcome in ("failure", "cancelled"):
            with self.subTest(outcome=outcome):
                results.summarise(None, self.out, ("schema tests", outcome))
                self.assertEqual(self.cases(), [("schema tests", "job step", "failed")])

    def test_a_skipped_step_is_a_skipped_test(self):
        results.summarise(None, self.out, ("sync test", "skipped"))
        self.assertEqual(self.cases(), [("sync test", "job step", "skipped")])

    def test_an_unknown_step_outcome_is_an_input_error(self):
        with self.assertRaises(gate.GateInputError):
            results.summarise(None, self.out, ("x", "maybe"))

    def test_tests_and_step_together(self):
        source = self.root / "raw"
        source.mkdir()
        (source / "TEST-a.xml").write_text(PASSWORD_XML)
        results.summarise(source, self.out, ("./gradlew ci", "failure"))
        self.assertEqual(len(self.cases()), 3)
        self.assertEqual(self.cases()[-1], ("./gradlew ci", "job step", "failed"))

    def test_names_with_markup_characters_survive(self):
        source = self.root / "raw"
        source.mkdir()
        (source / "r.xml").write_text(
            '<testsuite><testcase name="C3 dose &lt; 5 &amp; &quot;ml&quot;" classname="T"/></testsuite>')
        results.summarise(source, self.out, None)
        self.assertEqual(self.cases(), [('C3 dose < 5 & "ml"', "T", "passed")])

    def test_main_writes_the_file(self):
        code = results.main(["--step-name", "schema tests", "--step-outcome", "success",
                             "--out", str(self.out)])
        self.assertEqual(code, 0)
        self.assertEqual(self.cases(), [("schema tests", "job step", "passed")])

    def test_main_reports_bad_input_with_exit_2(self):
        code = results.main(["--step-name", "x", "--step-outcome", "maybe", "--out", str(self.out)])
        self.assertEqual(code, 2)


if __name__ == "__main__":
    unittest.main()
