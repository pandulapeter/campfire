# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Whether a release reached every store, and whether a run that did not should be run again.

    release_outcome.py summary                                  in publish-all.yml's closing job
    release_outcome.py next --run run.json --jobs jobs.jsonl    in finish-release.yml

`summary` reads the closing job's needs (NEEDS, as toJSON prints it), writes a table and what is uploaded by hand to
$GITHUB_STEP_SUMMARY, and fails where a store did not get the release. It is the run's one verdict: a job that got no
runner and went through on a later try still leaves the run red.

`next` prints what to do about the run: `rerun` where that closing job failed and another try is worth it (for a day
where a job got no runner or a store is still busy with another version, and once after any other failure, which may have
been the network's), `wait` while it is still running within that day, and `finished` otherwise.
"""

import argparse
import json
import os
import sys
from datetime import datetime, timedelta, timezone

from unacquired_jobs import never_started

CLOSING_JOB = "Release finished"
# The step of submit-app-store.yml and publish-windows.yml that fails while the store is busy with another version.
WAITING_STEP = "Wait for the store to take another version"
GIVE_UP_AFTER = timedelta(hours=24)
STORES = {"android": "Google Play", "windows": "Microsoft Store", "ios": "App Store", "macos": "Mac App Store",
          "web": "Web", "linux": "Linux"}
IMAGES = {"website-screenshots": "Website screenshots", "readme-screenshots": "README screenshots"}


def is_done(name, need, with_images):
    # These two end with a submission of their own, whose outcome outlives an earlier try that got no runner.
    if name in {"ios", "macos"}:
        return need["outputs"].get("submitted") == "true"
    if name in IMAGES and not with_images:
        return True
    return need["result"] == "success"


def summary(needs, run_url):
    with_images = needs["prepare"]["outputs"].get("screenshots") == "true"
    rows = [(label, is_done(name, needs[name], with_images)) for name, label in {**STORES, **IMAGES}.items()]
    lines = ["## The release", "", "| | |", "|---|---|", *(f"| {label} | {'done' if done else '**not done**'} |" for label, done in rows)]
    if with_images:
        lines += ["", f"Uploaded by hand: Google Play's Chromebook and foldable screenshots, in the `screenshots` artifact of [this run]({run_url}#artifacts)."]
    missing = [label for label, done in rows if not done]
    if missing:
        lines += ["", f"Not done: {', '.join(missing)}. Re-run the failed jobs to finish; what is done stays as it is."]
    return "\n".join(lines) + "\n", missing


def is_worth_finishing(run, now):
    return now - datetime.fromisoformat(run["created_at"].replace("Z", "+00:00")) <= GIVE_UP_AFTER


def waits_for_store(job):
    return any(step.get("name") == WAITING_STEP and step.get("conclusion") == "failure" for step in job.get("steps") or [])


def should_rerun(run, jobs, now):
    closing = [job for job in jobs if job["name"] == CLOSING_JOB]
    if run["conclusion"] != "failure" or not closing or closing[-1]["conclusion"] != "failure":
        return False
    if not is_worth_finishing(run, now):
        return False
    return run["run_attempt"] == 1 or any(never_started(job) or waits_for_store(job) for job in jobs)


def next_step(run, jobs, now):
    if run["status"] != "completed":
        return "wait" if is_worth_finishing(run, now) else "finished"
    return "rerun" if should_rerun(run, jobs, now) else "finished"


def main(arguments):
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("summary")
    following = commands.add_parser("next")
    following.add_argument("--run", required=True)
    following.add_argument("--jobs", required=True)
    options = parser.parse_args(arguments)
    if options.command == "summary":
        text, missing = summary(json.loads(os.environ["NEEDS"]), os.environ["RUN_URL"])
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as file:
            file.write(text)
        if missing:
            print(f"::error::Not released: {', '.join(missing)}.")
        return 1 if missing else 0
    with open(options.run, encoding="utf-8") as file:
        run = json.load(file)
    with open(options.jobs, encoding="utf-8") as file:
        jobs = [json.loads(line) for line in file if line.strip()]
    print(next_step(run, jobs, datetime.now(timezone.utc)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
