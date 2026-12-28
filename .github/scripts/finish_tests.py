# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Which run of tests.yml on main to run the failed jobs of again (finish-tests.yml), so that a commit nothing failed on does
not keep its red X. GitHub gives a commit one for any check that did not pass, a job cancelled for want of a runner among
them, whatever a later job of the run did; only another attempt of the same run replaces its checks. The attempt lists the
jobs that passed as they were and runs the rest, with whatever depends on them.

    finish_tests.py

Looks at the newest commit of main that tests.yml ran on, by a push or a dispatch from main (an older one is covered by its
run), and prints the ID of a run of it that is worth another attempt, or nothing where there is none:

- the run ended, not cancelled (by hand or by a newer push), a day old at most, and with a re-run left of GitHub's fifty;
- some job of its latest attempt never got a runner, and every other one passed or was skipped, the verdict's aside: a job
  that ran and failed leaves the commit red;
- no release is running, whose macOS jobs go first; its end is looked at again.

Exits 75 where the API does not yet know how a job of an ended run ended, for the caller to ask again.
"""

import json
import os
import sys
from datetime import datetime, timezone

from release_outcome import MAIN, GitHub, is_worth_finishing
from unacquired_jobs import NOT_SETTLED, never_started, unsettled

# tests.yml's job that judges the others, failing with any of them.
VERDICT = "Every test passed"
EVENTS = {"push", "workflow_dispatch"}
MOST_RERUNS = 50


class NotSettled(Exception):
    pass


class Repo(GitHub):
    def runs_on_main(self):
        """The latest runs of tests.yml of any event, newest first."""
        return json.loads(self.get(f"actions/workflows/tests.yml/runs?branch={MAIN}&per_page=30"))["workflow_runs"]

    def release_is_running(self):
        """Whatever GitHub calls it: a run whose jobs still wait for a runner is "queued" or "waiting", not "in_progress"."""
        runs = json.loads(self.get("actions/workflows/publish-all.yml/runs?event=release&per_page=10"))["workflow_runs"]
        return any(run["status"] != "completed" for run in runs)


def lacked_only_runners(jobs):
    """Whether some job never got a runner and no other but the verdict's failed."""
    pending = unsettled(jobs)
    if pending:
        raise NotSettled(f"Not ended yet as the API has it: {', '.join(pending)}.")
    missed = [job for job in jobs if job["conclusion"] not in {"success", "skipped"}]
    failed = [job["name"] for job in missed if not never_started(job) and job["name"] != VERDICT]
    if failed:
        print(f"Failed: {', '.join(failed)}.", file=sys.stderr)
    return not failed and any(never_started(job) for job in missed)


def run_to_finish(repo, now):
    """The ID of the run to run the failed jobs of again, or None."""
    # A pull request from a fork's own main has the same branch name.
    runs = [run for run in repo.runs_on_main() if run["event"] in EVENTS]
    candidates = [run for run in runs if run["head_sha"] == runs[0]["head_sha"] and run["status"] == "completed"
                  and run["conclusion"] not in {"success", "cancelled"} and run["run_attempt"] <= MOST_RERUNS
                  and is_worth_finishing(run, now)]
    for run in candidates:
        if lacked_only_runners(repo.jobs(run["id"], run["run_attempt"])):
            if repo.release_is_running():
                print("A release is running: its macOS jobs go first.", file=sys.stderr)
                return None
            return run["id"]
    return None


def main():
    try:
        run = run_to_finish(Repo(os.environ["GITHUB_REPOSITORY"]), datetime.now(timezone.utc))
    except NotSettled as reason:
        print(reason, file=sys.stderr)
        return NOT_SETTLED
    if run is not None:
        print(run)
    return 0


if __name__ == "__main__":
    sys.exit(main())
