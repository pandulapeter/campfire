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
import re
import unittest
from datetime import datetime, timezone
from pathlib import Path

import finish_tests

NOW = datetime(2026, 12, 24, 6, 0, tzinfo=timezone.utc)
WORKFLOWS = Path(__file__).parents[1] / "workflows"

LINUX_AND_WINDOWS = ["Run the tests", "Run the slowest UI tests", "Compile every platform",
                     "Start the Android release build", "Run the unit tests on Windows",
                     "Run the unit tests on an Android emulator", "Run the unit tests in headless Chrome",
                     "Start the Windows desktop release build", "Start the Linux arm64 desktop release build",
                     "Let a release go first, look for the iOS release build"]
IOS_RELEASE = "Start the iOS release build"
MACOS = "Run the unit and UI tests on macOS"
LEG_1 = "Run the iOS tests, part 1 / Compile the iOS app and run its tests (1/2)"
LEG_2 = "Run the iOS tests, part 2 / Compile the iOS app and run its tests (2/2)"
ASKED = "Ask whether the first try got a runner / Ask, and wait before another try"


def job(name, conclusion="success"):
    return {"name": name, "status": "completed" if conclusion else "in_progress", "conclusion": conclusion,
            "runner_name": "GitHub Actions 1000011303", "steps": [{"name": "Set up job"}]}


def unacquired(name):
    return {"name": name, "status": "completed", "conclusion": "cancelled", "runner_name": "", "steps": []}


def attempt(*others, verdict="failure"):
    """An attempt whose Linux and Windows jobs passed."""
    skipped = {"name": "Run the iOS tests, part 3", "status": "completed", "conclusion": "skipped", "runner_name": None, "steps": []}
    return [*map(job, LINUX_AND_WINDOWS), skipped, *others, job("Every test passed", verdict)]


# What the API answered for runs that were red with nothing failed, their skipped jobs but one left out: each passed on a
# later try inside the run, which left the first tries' cancelled checks on the commit.
RECORDED = {
    51492289114: ("push", attempt(unacquired(IOS_RELEASE), unacquired(MACOS), job(LEG_1), job(LEG_2), job(ASKED), job(ASKED),
                                  unacquired(f"{IOS_RELEASE}, again"), job(f"{MACOS}, again"),
                                  job("Ask whether the second try got a runner / Ask, and wait before another try"),
                                  job(f"{IOS_RELEASE}, a third time"), verdict="success")),
    51345953114: ("pull_request", attempt(job(IOS_RELEASE), unacquired(MACOS), unacquired(LEG_1), job(LEG_2), job(ASKED),
                                          job(f"Run the iOS tests, part 1 / {ASKED}"), job(f"{MACOS}, again"), job(f"{LEG_1}, again"),
                                          verdict="success")),
    51155287460: ("push", attempt(job(IOS_RELEASE), unacquired(MACOS), job(LEG_1), unacquired(LEG_2), job(ASKED),
                                  job(f"Run the iOS tests, part 2 / {ASKED}"), unacquired(f"{MACOS}, again"), job(f"{LEG_2}, again"),
                                  job("Ask whether the second try got a runner / Ask, and wait before another try"),
                                  job(f"{MACOS}, a third time"), verdict="success")),
}


def run(number=1, sha="new", event="push", status="completed", conclusion="failure", run_attempt=1, created="2026-12-24T02:32:06Z"):
    return {"id": number, "head_sha": sha, "event": event, "status": status, "conclusion": conclusion, "run_attempt": run_attempt,
            "created_at": created}


class Repo:
    def __init__(self, runs, jobs=None, releasing=False):
        self.runs, self.jobs_, self.releasing = runs, jobs or {}, releasing

    def runs_on_main(self):
        return self.runs

    def jobs(self, run_id, run_attempt):
        return self.jobs_[run_id, run_attempt]

    def release_is_running(self):
        return self.releasing


class FinishTestsTest(unittest.TestCase):
    without_runner = attempt(job(IOS_RELEASE), unacquired(MACOS), job(LEG_1), job(LEG_2))

    def found(self, *runs, jobs=None, releasing=False):
        jobs = jobs or {(each["id"], each["run_attempt"]): self.without_runner for each in runs}
        with contextlib.redirect_stderr(io.StringIO()):
            return finish_tests.run_to_finish(Repo(list(runs), jobs, releasing), NOW)

    def judged(self, jobs):
        return self.found(run(), jobs={(1, 1): jobs})

    def test_a_run_whose_jobs_only_lacked_a_runner_is_run_again(self):
        self.assertEqual(self.found(run()), 1)

    def test_the_recorded_runs_on_main_are_run_again_and_the_pull_requests_is_not(self):
        for number, (event, jobs) in RECORDED.items():
            with self.subTest(number):
                found = self.found(run(number, event=event), jobs={(number, 1): jobs})
                self.assertEqual(found, number if event == "push" else None)

    def test_a_real_failure_stays_red_even_beside_a_job_without_a_runner(self):
        self.assertIsNone(self.judged(attempt(job(IOS_RELEASE, "failure"), job(MACOS))))
        for conclusion in ["failure", "timed_out", "cancelled"]:
            with self.subTest(conclusion):
                self.assertIsNone(self.judged(attempt(job(IOS_RELEASE, conclusion), unacquired(MACOS))))

    def test_a_verdict_that_failed_alone_is_not_run_again(self):
        self.assertIsNone(self.judged(attempt(job(IOS_RELEASE), job(MACOS))))

    def test_a_verdict_that_got_no_runner_is_run_again(self):
        self.assertEqual(self.judged([job("Run the tests"), unacquired("Every test passed")]), 1)

    def test_a_run_that_passed_was_cancelled_or_has_not_ended_is_left_alone(self):
        self.assertIsNone(self.found(run(conclusion="success")))
        self.assertIsNone(self.found(run(conclusion="cancelled")))
        self.assertIsNone(self.found(run(status="in_progress", conclusion=None)))

    def test_the_latest_attempt_is_the_one_judged(self):
        jobs = {(1, 1): self.without_runner, (1, 2): attempt(job(IOS_RELEASE), job(MACOS, "failure"))}
        self.assertIsNone(self.found(run(run_attempt=2), jobs=jobs))
        jobs[1, 2] = self.without_runner
        self.assertEqual(self.found(run(run_attempt=2), jobs=jobs), 1)

    def test_an_older_commit_is_left_to_the_run_of_the_newer(self):
        self.assertIsNone(self.found(run(2, status="in_progress", conclusion=None), run(1, sha="old")))
        self.assertIsNone(self.found(run(2, conclusion="success"), run(1, sha="old")))

    def test_a_dispatched_run_of_the_same_commit_hides_no_push_run_and_is_finished_itself(self):
        self.assertEqual(self.found(run(2, event="workflow_dispatch", conclusion="success"), run(1)), 1)
        self.assertEqual(self.found(run(2, event="workflow_dispatch"), run(1, conclusion="success")), 2)

    def test_a_pull_request_from_a_forks_main_neither_supersedes_nor_is_run_again(self):
        self.assertEqual(self.found(run(2, sha="fork", event="pull_request"), run(1)), 1)

    def test_nothing_is_run_again_while_a_release_runs(self):
        self.assertIsNone(self.found(run(), releasing=True))

    def test_a_release_still_waiting_for_its_runners_counts_as_running(self):
        for status, is_running in [("queued", True), ("waiting", True), ("in_progress", True), ("completed", False)]:
            with self.subTest(status):
                repo = finish_tests.Repo("owner/name")
                repo.get = lambda path: json.dumps({"workflow_runs": [{"status": "completed"}, {"status": status}]})
                self.assertEqual(repo.release_is_running(), is_running)

    def test_it_ends_after_a_day_and_after_the_re_runs_github_allows(self):
        self.assertIsNone(self.found(run(created="2026-12-23T05:59:00Z")))
        self.assertEqual(self.found(run(run_attempt=50)), 1)
        self.assertIsNone(self.found(run(run_attempt=51)))

    def test_a_job_the_api_has_not_seen_end_is_asked_about_again(self):
        with self.assertRaises(finish_tests.NotSettled):
            self.judged(attempt(unacquired(MACOS), job(IOS_RELEASE, None)))

    def test_no_run_at_all_is_nothing_to_finish(self):
        self.assertIsNone(self.found())

    def test_the_workflows_agree_with_it(self):
        tests = (WORKFLOWS / "tests.yml").read_text(encoding="utf-8")
        self.assertIn(f"  verdict:\n    name: {finish_tests.VERDICT}\n", tests)
        names = {re.search(r"^name: '(.+)'$", (WORKFLOWS / file).read_text(encoding="utf-8"), re.MULTILINE).group(1)
                 for file in ["tests.yml", "publish-all.yml"]}
        listened = re.search(r"workflows: \[ (.+) \]", (WORKFLOWS / "finish-tests.yml").read_text(encoding="utf-8")).group(1)
        self.assertEqual({name.strip("' ") for name in listened.split(",")}, names)

    def test_a_run_on_main_asks_for_no_second_try_of_its_own(self):
        for file in ["tests.yml", "ios-tests.yml"]:
            text = (WORKFLOWS / file).read_text(encoding="utf-8")
            first_askers = re.findall(r"name: Ask whether the first try got a runner\n    needs: .+\n    if: (.+)", text)
            self.assertEqual(len(first_askers), text.count("name: Ask whether the first try got a runner"))
            for condition in first_askers:
                self.assertIn("github.ref != 'refs/heads/main'", condition)


if __name__ == "__main__":
    unittest.main()
