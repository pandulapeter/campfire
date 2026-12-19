# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import re
import unittest
from pathlib import Path

from job_verdict import NOT_UNITS
from push_run_commits import READERS, commits, ignored_paths, only_ignored

GITHUB = Path(__file__).parents[1]
TESTS = (GITHUB / "workflows" / "tests.yml").read_text(encoding="utf-8")


class PushRunCommitsTest(unittest.TestCase):

    def test_the_ignored_paths_are_read_from_tests_yml(self):
        self.assertEqual(["documentation/**"], ignored_paths(TESTS))

    def test_a_path_matches_as_github_filters_it(self):
        self.assertTrue(only_ignored(["documentation/ROADMAP.md", "documentation/store-listings/play/en.md"], ["documentation/**"]))
        self.assertFalse(only_ignored(["documentation/ROADMAP.md", "gradle.properties"], ["documentation/**"]))
        self.assertFalse(only_ignored(["documentation.md"], ["documentation/**"]))
        self.assertFalse(only_ignored(["docs/a/b.md"], ["docs/*"]))

    def test_the_walk_stops_at_the_first_commit_with_other_changes(self):
        changed = {"b": ["documentation/ROADMAP.md"], "c": ["documentation/ROADMAP.md", "app/x.kt"], "d": ["documentation/a.md"]}
        self.assertEqual(["a", "b"], commits("a", ["b", "c", "d"], changed.get, ["documentation/**"], 40))

    def test_the_walk_is_bounded_and_stops_where_the_history_does(self):
        self.assertEqual(["a", "b"], commits("a", ["b", "c", "d"], lambda commit: ["documentation/a.md"], ["documentation/**"], 2))
        self.assertEqual(["a"], commits("a", ["b"], lambda commit: None, ["documentation/**"], 40))

    def test_every_job_that_runs_a_script_reading_the_ignored_paths_is_a_reader(self):
        jobs = re.split(r"^  (?=[a-z0-9-]+:\n)", TESTS.split("\njobs:\n", 1)[1], flags=re.MULTILINE)
        readers = set()
        for block in jobs:
            header = re.match(r"([a-z0-9-]+):\n    name: (.+)\n", block)
            if not header or NOT_UNITS.search(header.group(1)):
                continue
            for script in set(re.findall(r"\.github/scripts/([a-z_]+\.py)", block)):
                text = (GITHUB / "scripts" / script).read_text(encoding="utf-8")
                if any(path.split("*")[0] in text for path in ignored_paths(TESTS)):
                    readers.add(header.group(2).strip())
        self.assertEqual(set(READERS), readers)


if __name__ == "__main__":
    unittest.main()
