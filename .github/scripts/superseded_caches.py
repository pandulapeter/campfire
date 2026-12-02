# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

"""
Names the GitHub Actions cache entries the Gradle builds will never restore again, so that `prune-caches.yml` can
delete them before they push the ones in use out of the repository's 10 GB.

Every entry `.github/actions/setup-jdk` saves is keyed `<group>@<version>`: the group names what and for which runner
(`gradle-build-cache-test-Linux-X64`, `gradle-dependencies-macOS-ARM64`, `kotlin-native-macOS-ARM64`), the version is a
run's ID, a hash of the build files, or the Kotlin version. A job restores only the newest entry of its group, so every
older one of the same group and branch is superseded. Keys of any other shape are not the builds' and are left alone.

The entries are the API's (`gh api --paginate repos/<repository>/actions/caches --jq '.actions_caches[]'`, one object a
line). Prints the ID of each entry to delete, one a line.

    superseded_caches.py < caches.jsonl
"""

import json
import sys

PREFIXES = ("gradle-build-cache-", "gradle-dependencies-", "kotlin-native-")


def group_of(entry):
    """The group and branch of one of the builds' entries, or None for an entry of any other kind."""
    key = entry["key"]
    if not key.startswith(PREFIXES) or "@" not in key:
        return None
    return key.split("@", 1)[0], entry.get("ref")


def superseded(entries):
    """Returns the entries of the builds' groups that a newer entry of the same group and branch replaces."""
    newest = {}
    for entry in entries:
        group = group_of(entry)
        if group is not None and (group not in newest or entry["created_at"] > newest[group]["created_at"]):
            newest[group] = entry
    return [entry for entry in entries if group_of(entry) is not None and newest[group_of(entry)] is not entry]


def main():
    entries = [json.loads(line) for line in sys.stdin if line.strip()]
    for entry in superseded(entries):
        print(entry["id"])


if __name__ == "__main__":
    main()
