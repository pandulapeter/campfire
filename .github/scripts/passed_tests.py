# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Says which stores' tests passed, for tests.yml, so that a release holds back only the stores whose own tests did not:
each argument names a store and the jobs it waits for, and `<store>=true` or `<store>=false` is printed for
$GITHUB_OUTPUT. The jobs' results are tests.yml's `needs`, as JSON, in $RESULTS. A job that got no runner has a second and
a third try, `<job>-again` and `<job>-third`, any of whose success is the job's.

    passed_tests.py android=test,compile,test-android ios=compile-ios
"""

import json
import os
import sys


def has_passed(results, job):
    return any(results.get(name, {}).get("result") == "success" for name in (job, f"{job}-again", f"{job}-third"))


def main(arguments):
    results = json.loads(os.environ["RESULTS"])
    for argument in arguments:
        store, jobs = argument.split("=", 1)
        failed = [job for job in jobs.split(",") if not has_passed(results, job)]
        if failed:
            print(f"{store} waits for tests that did not pass: {', '.join(failed)}", file=sys.stderr)
        print(f"{store}={'false' if failed else 'true'}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
