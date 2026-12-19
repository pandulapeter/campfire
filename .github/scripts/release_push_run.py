# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
What the push run a release relies on (publish-all.yml's prepare, the step waiting for it) leaves the release to test:
the units of tests.yml the run did not pass (`job_verdict.py`), a cancelled run's skipped ones counted as untried, since
GitHub lists a job calling a workflow that the cancel kept from starting as skipped; and where the run is an
ancestor's, whose code is the release's (`push_run_commits.py`), what alone reads the paths tests.yml's push ignores
(`READERS`) as well, sorted and once each.

    release_push_run.py --workflow .github/workflows/tests.yml --run push.json --jobs push-jobs.jsonl --sha <commit>

`--run` holds the run as the API lists it, `--jobs` its attempt's jobs, a JSON object a line. Prints the JSON list of
the units to test and nothing else, for $GITHUB_OUTPUT's `only`; the table of every unit goes to stderr and to
$GITHUB_STEP_SUMMARY where it is set.
"""

import argparse
import json
import sys

import push_run_commits
from job_verdict import PASSED, expected_tests, read_jobs, report, tests_verdict, units


def left_to_test(expected, run, jobs, sha):
    """The verdict, each unit's state, and the units the release tests itself, for the run of `sha` or an ancestor."""
    states = units(jobs, cancelled=run.get("conclusion") == "cancelled")
    verdict, judged = tests_verdict(expected, [states])
    retest = [unit for unit, state in judged.items() if state != PASSED]
    only = sorted(set(retest) | set(push_run_commits.READERS)) if run.get("head_sha") != sha else retest
    return verdict, judged, only


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("--workflow", required=True)
    parser.add_argument("--run", required=True)
    parser.add_argument("--jobs", required=True)
    parser.add_argument("--sha", required=True)
    options = parser.parse_args(arguments)
    with open(options.workflow, encoding="utf-8") as file:
        expected = expected_tests(file.read())
    with open(options.run, encoding="utf-8") as file:
        run = json.load(file)
    verdict, judged, only = left_to_test(expected, run, read_jobs(options.jobs), options.sha)
    report(verdict, judged)
    print(json.dumps(only, separators=(",", ":")))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
