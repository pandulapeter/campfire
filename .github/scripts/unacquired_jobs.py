# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Whether a job never got a runner, so that a workflow can run it again.

GitHub gives up on a job it finds no hosted runner for after a quarter of an hour ("The job was not acquired by Runner
of type hosted even after multiple attempts") and cancels it without a step run: macOS runners have run short often
enough to cost releases their screenshots, and once the iOS compile and with it every store build. Such a job is worth
a second try; one that ran and failed is not.

The jobs are the run attempt's as the API lists them (`gh api --paginate .../attempts/N/jobs --jq '.jobs[]'`, one
object a line), where a job of a called workflow is named "<caller's job> / <title>"; a job is found by the last name of
that path, so each job a workflow retries has a name of its own in the whole run (an iOS test leg's names its part).
Prints `retry=true` when the job titled so never started, else `retry=false`.

    unacquired_jobs.py --title 'Run the unit and UI tests on macOS' --jobs jobs.jsonl

The API may not yet know how a job just cancelled ended, though its dependents already run: a job it judges with no
conclusion exits 75 having printed nothing, for the caller to ask again.

Asked of the API, not of `needs.<job>.result`: GitHub hands its dependents such a job's result as `abandoned`, a value
its documentation does not list (the API says `cancelled`), and it never says whether the job started.
"""

import argparse
import json
import sys


NOT_SETTLED = 75


def never_started(job):
    return job.get("conclusion") == "cancelled" and not job.get("runner_name") and not job.get("steps")


def jobs_titled(jobs, title):
    """The job called title, or the legs of a matrix GitHub names `title (value, …)`."""
    leaves = [(job.get("name", "").split(" / ")[-1], job) for job in jobs]
    return [job for leaf, job in leaves if leaf == title or leaf.startswith(f"{title} (")]


def unsettled(jobs):
    """The names of the jobs the API does not yet say ended."""
    return [job.get("name") for job in jobs if job is not None and job.get("conclusion") is None]


def is_worth_retrying(jobs):
    """Whether any of the jobs never started, and every other one passed."""
    return any(never_started(job) for job in jobs) and all(never_started(job) or job.get("conclusion") == "success" for job in jobs)


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("--title", required=True)
    parser.add_argument("--jobs", required=True)
    options = parser.parse_args(arguments)
    with open(options.jobs, encoding="utf-8") as file:
        jobs = [json.loads(line) for line in file if line.strip()]
    # A release calls screenshots.yml twice, each call skipping the other's jobs, which have the same names.
    judged = jobs_titled([job for job in jobs if job.get("conclusion") != "skipped"], options.title)
    pending = unsettled(judged)
    if pending:
        print(f"Not ended yet as the API has it: {', '.join(pending)}.", file=sys.stderr)
        return NOT_SETTLED
    print(f"retry={'true' if is_worth_retrying(judged) else 'false'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
