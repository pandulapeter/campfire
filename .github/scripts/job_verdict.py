# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
What jobs did, as the API lists them, judged by what each job stands for: never by a result GitHub hands a dependent
(a job that got no runner is `abandoned` there, undocumented) nor by a called workflow's outputs, which a caller may
not be handed after such a job (what kept 6.1.0's Apple stores from their release).

The API names a job by the path of the workflows that called it: "<caller's job> / <called job> / ...". A *unit* is
the first name of that path under a prefix (`Tests / ` for the tests a release calls, `iOS / ` for a store's jobs,
nothing for a workflow's own run), with ", again" and ", a third time" taken off: a job, its later tries, and every job
of a workflow it calls are one unit. A job with an asker anywhere in its path ("Ask ...", find-unacquired.yml's) is no
unit's. A unit is

    passed      some try succeeded
    skipped     every job of it was skipped by its own condition
    running     a job of it has not ended
    waiting     a try failed in the step that waits for a store to take another version
    failed      a try ran and did not succeed
    unacquired  no try got a runner

`tests` judges tests.yml: its units are the names of its jobs but the later tries, the askers, and the verdict job,
read from the workflow file (and the first macOS jobs' gate), and each is judged by the newest run that tried it (a release's own tests come after the
push run it reuses, a later dispatch after both); a unit no run tried is missing, one every run skipped passed (an iOS
release build an earlier push started from the same files). Any failure is the verdict, then anything running, then
anything missing or without a runner (`unacquired`: nothing failed, but something is still to be run); `passed` only
when every unit passed. Prints `verdict=<…>` and `retest=<JSON list of the units not passed>` for $GITHUB_OUTPUT, a
table to $GITHUB_STEP_SUMMARY where it is set, and exits 75 with `--settled` while a unit is running: the API lags a
called workflow's end by seconds, for the caller to ask again.

    job_verdict.py tests --workflow .github/workflows/tests.yml --jobs push.jsonl --jobs 'release.jsonl=Tests / '

Each `--jobs` file holds one run attempt's jobs, a JSON object a line (`gh api --paginate --jq '.jobs[]' …`), oldest
run first; `=<prefix>` follows the path where the run's jobs sit under a caller. `--cancelled <file>` names one of those
files as a cancelled run's: GitHub lists a job calling a workflow that the cancel kept from starting as skipped, which
says nothing of its tests, so such a run's skipped units count as not tried there.
"""

import argparse
import json
import os
import re
import sys

from unacquired_jobs import NOT_SETTLED, never_started

PASSED, SKIPPED, RUNNING, WAITING, FAILED, UNACQUIRED, MISSING = (
    "passed", "skipped", "running", "waiting", "failed", "unacquired", "missing")
RETRY_SUFFIXES = (", again", ", a third time")
# The step of submit-app-store.yml and publish-windows.yml that fails while the store is busy with another version.
WAITING_STEP = "Wait for the store to take another version"
# tests.yml's jobs that are not tests: the later tries are their first try's unit, the rest ask or judge, or (the first
# macOS jobs' gate) only hold a push back while a release runs.
NOT_UNITS = re.compile(r"-(again|third|unacquired)$|^(verdict|ios-release-inputs)$")


def unit_of(name, prefix=""):
    if not name.startswith(prefix):
        return None
    path = name[len(prefix):].split(" / ")
    if not path[0] or any(part.startswith("Ask ") for part in path):
        return None
    unit = path[0]
    for suffix in RETRY_SUFFIXES:
        if unit.endswith(suffix):
            unit = unit[:-len(suffix)]
    return unit


def waits_for_store(job):
    return any(step.get("name") == WAITING_STEP and step.get("conclusion") == "failure" for step in job.get("steps") or [])


def state_of(jobs):
    if all(job.get("conclusion") == "skipped" for job in jobs):
        return SKIPPED
    if any(job.get("conclusion") == "success" for job in jobs):
        return PASSED
    if any(job.get("status", "completed") != "completed" or job.get("conclusion") is None for job in jobs):
        return RUNNING
    ran = [job for job in jobs if job.get("conclusion") != "skipped" and not never_started(job)]
    if any(waits_for_store(job) for job in ran):
        return WAITING
    return FAILED if ran else UNACQUIRED


def units(jobs, prefix="", cancelled=False):
    """Each unit of the jobs under the prefix, with its state; a cancelled run's skipped units left out."""
    grouped = {}
    for job in jobs:
        unit = unit_of(job.get("name", ""), prefix)
        if unit is not None:
            grouped.setdefault(unit, []).append(job)
    states = {unit: state_of(members) for unit, members in grouped.items()}
    return {unit: state for unit, state in states.items() if not (cancelled and state == SKIPPED)}


def outcome(states):
    """One state for a set of units, such as a store's jobs: the worst of them, `passed` once every one passed or was
    skipped, and None where there are none or every one was skipped (it never ran)."""
    values = set(states.values())
    for state in (RUNNING, FAILED, WAITING, UNACQUIRED, MISSING):
        if state in values:
            return state
    return PASSED if PASSED in values else None


def expected_tests(workflow_text):
    """The names of tests.yml's units: every job's but the later tries', the askers', and the verdict's."""
    jobs = re.findall(r"^  ([a-z0-9-]+):\n    name: (.+)$", workflow_text, re.MULTILINE)
    return [name.strip() for job, name in jobs if not NOT_UNITS.search(job)]


def tests_verdict(expected, sources):
    """The verdict and each unit's state; sources are each run's units, oldest first."""
    judged = {}
    for unit in expected:
        states = [source[unit] for source in sources if unit in source]
        tried = [state for state in states if state != SKIPPED]
        judged[unit] = tried[-1] if tried else PASSED if states else MISSING
    values = set(judged.values())
    if values & {FAILED, WAITING}:
        verdict = FAILED
    elif RUNNING in values:
        verdict = RUNNING
    elif values & {UNACQUIRED, MISSING}:
        verdict = UNACQUIRED
    else:
        verdict = PASSED
    return verdict, judged


def table(verdict, judged):
    lines = ["## Tests", "", f"Verdict: **{verdict}**", "", "| | |", "|---|---|"]
    lines += [f"| {unit} | {state if state == PASSED else f'**{state}**'} |" for unit, state in judged.items()]
    return "\n".join(lines) + "\n"


def report(verdict, judged):
    """The table of every unit, to stderr and appended to $GITHUB_STEP_SUMMARY where it is set."""
    text = table(verdict, judged)
    print(text, file=sys.stderr)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as file:
            file.write(text)


def read_jobs(path):
    with open(path, encoding="utf-8") as file:
        return [json.loads(line) for line in file if line.strip()]


def main(arguments):
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    tests = commands.add_parser("tests")
    tests.add_argument("--workflow", required=True)
    tests.add_argument("--jobs", action="append", default=[])
    tests.add_argument("--cancelled", action="append", default=[])
    tests.add_argument("--settled", action="store_true")
    options = parser.parse_args(arguments)
    with open(options.workflow, encoding="utf-8") as file:
        expected = expected_tests(file.read())
    sources = []
    for argument in options.jobs:
        path, _, prefix = argument.partition("=")
        sources.append(units(read_jobs(path), prefix, cancelled=path in options.cancelled))
    verdict, judged = tests_verdict(expected, sources)
    if options.settled and verdict == RUNNING:
        print("Not every test has ended as the API has it.", file=sys.stderr)
        return NOT_SETTLED
    report(verdict, judged)
    retest = [unit for unit, state in judged.items() if state != PASSED]
    print(f"verdict={verdict}")
    print(f"retest={json.dumps(retest, separators=(',', ':'))}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
