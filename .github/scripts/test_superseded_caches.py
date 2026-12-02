# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from superseded_caches import superseded


def entry(identifier, key, created_at, ref="refs/heads/main"):
    return {"id": identifier, "key": key, "created_at": created_at, "ref": ref}


class SupersededCachesTest(unittest.TestCase):

    def test_only_the_newest_entry_of_a_group_is_kept(self):
        older = entry(1, "gradle-build-cache-test-Linux-X64@100.1", "2026-12-01T10:00:00Z")
        newer = entry(2, "gradle-build-cache-test-Linux-X64@101.1", "2026-12-02T10:00:00Z")
        self.assertEqual(superseded([newer, older]), [older])

    def test_jobs_and_runners_are_groups_of_their_own(self):
        entries = [
            entry(1, "gradle-build-cache-test-Linux-X64@100.1", "2026-12-01T10:00:00Z"),
            entry(2, "gradle-build-cache-test-web-Linux-X64@101.1", "2026-12-02T10:00:00Z"),
            entry(3, "gradle-dependencies-Linux-X64@abc", "2026-12-01T10:00:00Z"),
            entry(4, "gradle-dependencies-macOS-ARM64@abc", "2026-12-02T10:00:00Z"),
            entry(5, "kotlin-native-macOS-ARM64@2.5.0-Beta1", "2026-12-02T10:00:00Z"),
        ]
        self.assertEqual(superseded(entries), [])

    def test_a_new_kotlin_version_replaces_the_old_toolchain(self):
        old = entry(1, "kotlin-native-macOS-ARM64@2.4.20", "2026-12-01T10:00:00Z")
        new = entry(2, "kotlin-native-macOS-ARM64@2.5.0-Beta1", "2026-12-02T10:00:00Z")
        self.assertEqual(superseded([old, new]), [old])

    def test_each_branch_keeps_its_own_newest(self):
        main = entry(1, "gradle-dependencies-Linux-X64@abc", "2026-12-01T10:00:00Z")
        branch = entry(2, "gradle-dependencies-Linux-X64@def", "2026-12-02T10:00:00Z", ref="refs/pull/7/merge")
        self.assertEqual(superseded([main, branch]), [])

    def test_entries_of_another_kind_are_left_alone(self):
        entries = [
            entry(1, "setup-java-Linux-x64-gradle-abc", "2026-12-01T10:00:00Z"),
            entry(2, "setup-java-Linux-x64-gradle-def", "2026-12-02T10:00:00Z"),
            entry(3, "gradle-build-cache-test-Linux-X64", "2026-12-01T10:00:00Z"),
        ]
        self.assertEqual(superseded(entries), [])


if __name__ == "__main__":
    unittest.main()
