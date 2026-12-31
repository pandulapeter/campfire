# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Names, by one hash, everything the iOS release build and its start check are made of, so that tests.yml can leave out
`ios-release` (the better part of an hour, which no build cache spares: Kotlin/Native's release link is not cacheable)
for a commit whose iOS app is, file for file, one it already built and started.

A file counts unless it is known not to reach the iOS app: what is not listed here is an input, so a new folder or
source set runs the job until it is named. Left out are the notes and plans, the tests' source sets, the other
platforms' source sets and apps, the tools (but the song files the flows open), the IDE's and Claude's settings, and of
`.github` everything but what the job itself runs. Content decides, never a path's history: the hash is of each counted file's path, mode, and blob, as
the commit's tree has them.

Prints `hash=<sha256>` for $GITHUB_OUTPUT.

    ios_release_inputs.py [COMMIT]
"""

import hashlib
import re
import subprocess
import sys

LEFT_OUT_FOLDERS = (
    ".claude/",
    ".githooks/",
    ".idea/",
    ".run/",
    "app/android/",
    "app/desktop/",
    "app/web/",
    "documentation/",
    "kotlin-js-store/",
    "tools/",
)
LEFT_OUT_FILES = ("README.md", "AGENTS.md", "CONTRIBUTING.md", ".git-blame-ignore-revs")
# The other platforms' source sets, and every test's.
LEFT_OUT_SOURCE_SETS = re.compile(r"/src/(androidMain|debug|desktopMain|jvmSharedMain|wasmJsMain|[A-Za-z]+Test)/")
# What the job runs of .github: the workflow, the actions it uses, its scripts, the flows, and this one.
GITHUB_INPUTS = (
    ".github/workflows/tests.yml",
    ".github/actions/setup-jdk/",
    ".github/actions/save-gradle-cache/",
    ".github/flows/",
    ".github/scripts/install_maestro.sh",
    ".github/scripts/ios_release_inputs.py",
    ".github/scripts/run_ios_flows.sh",
    ".github/scripts/run_ios_gestures.sh",
    ".github/scripts/start_ios_release_build.sh",
    ".github/scripts/with_memory_samples.sh",
)
# The song files run_ios_flows.sh opens, in a test source set of the tools.
FLOW_FIXTURES = "tools/screenshots/src/test/resources/songs/"


def is_input(path):
    """Whether the file at this path may reach the iOS release build or its start check."""
    if path.startswith(".github/"):
        return path.startswith(GITHUB_INPUTS)
    if path.startswith(FLOW_FIXTURES):
        return True
    if path.startswith(LEFT_OUT_FOLDERS) or path in LEFT_OUT_FILES:
        return False
    if path == "CLAUDE.md" or path.endswith("/CLAUDE.md"):
        return False
    return not LEFT_OUT_SOURCE_SETS.search(path)


def fingerprint(entries):
    """The hash of the counted files among a tree's entries, each `<mode> <type> <blob>\\t<path>` as git lists it."""
    digest = hashlib.sha256()
    for entry in sorted(entries):
        if is_input(entry.split("\t", 1)[1]):
            digest.update(entry.encode("utf-8") + b"\0")
    return digest.hexdigest()


def main(arguments):
    commit = arguments[0] if arguments else "HEAD"
    listing = subprocess.run(["git", "ls-tree", "-r", "-z", commit], check=True, capture_output=True).stdout
    print(f"hash={fingerprint(entry for entry in listing.decode('utf-8').split(chr(0)) if entry)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
