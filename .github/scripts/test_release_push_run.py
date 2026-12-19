# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import contextlib
import io
import json
import os
import tempfile
import unittest
import unittest.mock
from pathlib import Path

from job_verdict import expected_tests
from release_push_run import left_to_test, main
from test_job_verdict import job, skipped, unacquired

WORKFLOW = Path(__file__).parents[1] / "workflows" / "tests.yml"
EXPECTED = expected_tests(WORKFLOW.read_text(encoding="utf-8"))
IOS_RELEASE = "Start the iOS release build"
MACOS_RELEASE = "Start the macOS desktop release build"
MACOS_TESTS = "Run the unit and UI tests on macOS"
ASKER = "Ask whether the first try got a runner"


def run(**changes):
    return {"id": 1, "run_attempt": 1, "head_sha": "a", "status": "completed", "conclusion": "success", "html_url": "u", **changes}


def passed_except(*names):
    """A job that passed for every expected unit but those named, which the case adds itself."""
    return [job(unit) for unit in EXPECTED if unit not in names]


def steps(count):
    return [{"name": f"Step {index}"} for index in range(count)]


class LeftToTestTest(unittest.TestCase):

    def only(self, run_, jobs, sha="a"):
        return left_to_test(EXPECTED, run_, jobs, sha)[2]

    def test_a_passed_run_of_this_commit_leaves_nothing(self):
        self.assertEqual([], self.only(run(), passed_except()))

    def test_a_run_of_this_commit_leaves_what_it_did_not_pass_in_the_workflows_order(self):
        jobs = passed_except(IOS_RELEASE, "Run the unit tests on Windows") + [
            unacquired("Run the unit tests on Windows"),
            job(IOS_RELEASE, "failure"),
        ]
        self.assertEqual([IOS_RELEASE, "Run the unit tests on Windows"], self.only(run(conclusion="failure"), jobs))

    def test_an_ancestors_passed_run_leaves_the_readers(self):
        self.assertEqual(["Run the tests"], self.only(run(head_sha="b"), passed_except()))

    def test_an_ancestors_run_adds_the_readers_sorted_and_once(self):
        failed = run(head_sha="b", conclusion="failure")
        self.assertEqual(["Run the tests", IOS_RELEASE], self.only(failed, passed_except(IOS_RELEASE) + [job(IOS_RELEASE, "failure")]))
        jobs = passed_except(IOS_RELEASE, "Run the tests") + [job(IOS_RELEASE, "failure"), job("Run the tests", "failure")]
        self.assertEqual(["Run the tests", IOS_RELEASE], self.only(failed, jobs))

    def test_run_50512669751_cancelled_while_its_tests_ran(self):
        jobs = passed_except("Run the tests", IOS_RELEASE, MACOS_RELEASE) + [
            job("Run the tests", "cancelled", steps=steps(26)),
            job(IOS_RELEASE, "cancelled", steps=steps(16)),
            unacquired(MACOS_RELEASE),
            unacquired(f"{MACOS_RELEASE}, again"),
            unacquired(f"{MACOS_RELEASE}, a third time"),
            skipped(ASKER),
            skipped(ASKER),
            skipped(ASKER),
        ]
        self.assertEqual(["Run the tests", IOS_RELEASE, MACOS_RELEASE], self.only(run(conclusion="cancelled"), jobs))

    def test_runs_50515298520_and_50497395808_retries_cancelled_after_a_first_try_passed(self):
        jobs = passed_except()
        for unit in (MACOS_TESTS, MACOS_RELEASE, IOS_RELEASE):
            jobs += [unacquired(f"{unit}, again"), unacquired(f"{unit}, a third time")]
        self.assertEqual([], self.only(run(conclusion="cancelled"), jobs))

    def test_a_cancelled_runs_never_started_ios_legs_are_tested_again(self):
        jobs = passed_except("Run the iOS tests, part 1", "Run the iOS tests, part 2") + [
            skipped("Run the iOS tests, part 1"),
            skipped("Run the iOS tests, part 2"),
        ]
        self.assertEqual(["Run the iOS tests, part 1", "Run the iOS tests, part 2"], self.only(run(conclusion="cancelled"), jobs))

    def test_a_finished_runs_skipped_ios_leg_passed(self):
        jobs = passed_except("Run the iOS tests, part 1", "Run the iOS tests, part 2") + [
            skipped("Run the iOS tests, part 1"),
            skipped("Run the iOS tests, part 2"),
        ]
        self.assertEqual([], self.only(run(), jobs))

    def test_run_50363924306_cancelled_before_any_job_leaves_everything(self):
        self.assertEqual(EXPECTED, self.only(run(conclusion="cancelled"), []))

    def test_a_run_not_ended_leaves_what_is_running(self):
        jobs = passed_except("Run the tests") + [job("Run the tests", None, status="in_progress")]
        self.assertEqual(["Run the tests"], self.only(run(status="in_progress", conclusion=None), jobs))


class MainTest(unittest.TestCase):

    def test_main_prints_the_list_alone_and_one_table(self):
        with tempfile.TemporaryDirectory() as folder:
            run_path = os.path.join(folder, "push.json")
            jobs_path = os.path.join(folder, "push-jobs.jsonl")
            summary_path = os.path.join(folder, "summary.md")
            with open(run_path, "w", encoding="utf-8") as file:
                json.dump(run(head_sha="b"), file)
            with open(jobs_path, "w", encoding="utf-8") as file:
                file.write("".join(json.dumps(item) + "\n" for item in passed_except()))
            output, errors = io.StringIO(), io.StringIO()
            arguments = ["--workflow", str(WORKFLOW), "--run", run_path, "--jobs", jobs_path, "--sha", "a"]
            with unittest.mock.patch.dict(os.environ, {"GITHUB_STEP_SUMMARY": summary_path}), \
                    contextlib.redirect_stdout(output), contextlib.redirect_stderr(errors):
                self.assertEqual(0, main(arguments))
            self.assertEqual('["Run the tests"]\n', output.getvalue())
            with open(summary_path, encoding="utf-8") as file:
                self.assertEqual(1, file.read().count("## Tests"))


if __name__ == "__main__":
    unittest.main()
