# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
The commits whose push run of tests.yml a release may rely on (publish-all.yml's prepare): the release's own, then each
first-parent ancestor that differs from it only in the paths tests.yml's push leaves out (`paths-ignore`, read from the
workflow, so the two never drift), newest first, at most `--most`. A push of such a commit starts no run, so the newest
run of these tested the release's code; what alone reads the ignored paths (`READERS`, tests.yml's jobs) is tested again
where the run found is an ancestor's.

    push_run_commits.py --workflow .github/workflows/tests.yml [--most 40]

Prints one SHA a line, then `readers=<JSON list>`. Needs the history (a checkout with fetch-depth); the walk stops where
it ends.
"""

import argparse
import json
import re
import subprocess
import sys

# tests.yml's jobs that read the paths its push ignores: the store listings' checks (check_store_listings.py,
# store_listings.py --check). Kept true by test_push_run_commits.py, against the scripts the jobs run.
READERS = ["Run the tests"]


def ignored_paths(workflow_text):
    """The push trigger's paths-ignore, as tests.yml writes it: one flow list."""
    found = re.search(r"^  push:\n(?:    .*\n)*?    paths-ignore: \[(.*)\]$", workflow_text, re.MULTILINE)
    if not found:
        return []
    return [item.strip().strip("'\"") for item in found.group(1).split(",") if item.strip()]


def pattern(glob):
    """GitHub's path filter: ** across folders, * within one."""
    parts = re.split(r"(\*\*|\*)", glob)
    return re.compile("".join(".*" if part == "**" else "[^/]*" if part == "*" else re.escape(part) for part in parts) + r"\Z")


def only_ignored(files, globs):
    patterns = [pattern(glob) for glob in globs]
    return all(any(each.match(path) for each in patterns) for path in files)


def commits(head, ancestors, changed, globs, most):
    """head, then each ancestor (first parent, newest first) changed from head only in the ignored paths."""
    found = [head]
    for ancestor in ancestors[:most - 1]:
        files = changed(ancestor)
        if files is None or not only_ignored(files, globs):
            break
        found.append(ancestor)
    return found


def git(*arguments):
    result = subprocess.run(["git", *arguments], capture_output=True, text=True)
    return result.stdout.split() if result.returncode == 0 else None


def main(arguments):
    parser = argparse.ArgumentParser()
    parser.add_argument("--workflow", required=True)
    parser.add_argument("--most", type=int, default=40)
    options = parser.parse_args(arguments)
    with open(options.workflow, encoding="utf-8") as file:
        globs = ignored_paths(file.read())
    head = (git("rev-parse", "HEAD") or [""])[0]
    ancestors = (git("rev-list", "--first-parent", f"--max-count={options.most}", "HEAD") or [head])[1:]
    found = commits(head, ancestors, lambda ancestor: git("diff", "--name-only", ancestor, "HEAD"), globs, options.most)
    print("\n".join(found))
    print(f"readers={json.dumps(READERS, separators=(',', ':'))}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
