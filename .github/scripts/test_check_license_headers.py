# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2027.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from check_license_headers import missing_headers, outdated_years, with_year

KOTLIN_HEADER = """/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire
"""

MARKDOWN_HEADER = """<!--
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :libs:chordpro
"""


def check(files):
    return missing_headers(list(files), files.__getitem__)


class MissingHeadersTest(unittest.TestCase):

    def test_a_file_with_the_header_passes(self):
        self.assertEqual(check({"libs/chordpro/src/commonMain/kotlin/Song.kt": KOTLIN_HEADER}), [])

    def test_a_file_without_the_header_fails(self):
        self.assertEqual(
            check({"libs/chordpro/src/commonMain/kotlin/Song.kt": "package com.pandulapeter.campfire\n"}),
            ["libs/chordpro/src/commonMain/kotlin/Song.kt"],
        )

    def test_a_file_in_the_allow_list_passes(self):
        self.assertEqual(check({".run/Desktop.run.xml": "<component/>\n", "gradle/wrapper/gradle-wrapper.properties": ""}), [])

    def test_the_html_comment_form_of_claude_md_passes(self):
        self.assertEqual(check({"libs/chordpro/CLAUDE.md": MARKDOWN_HEADER}), [])

    def test_a_claude_md_without_the_header_fails(self):
        self.assertEqual(check({"libs/chordpro/CLAUDE.md": "# :libs:chordpro\n"}), ["libs/chordpro/CLAUDE.md"])

    def test_xml_is_checked_only_under_src(self):
        self.assertEqual(
            check({"app/desktop/AppxManifest.xml": "<Package/>\n", "app/android/src/main/res/xml/backup.xml": "<x/>\n"}),
            ["app/android/src/main/res/xml/backup.xml"],
        )

    def test_files_of_other_kinds_are_not_checked(self):
        self.assertEqual(check({"README.md": "# Campfire\n", "presentation/src/commonMain/composeResources/files/a.json": "{}"}), [])


class HeaderYearTest(unittest.TestCase):

    def test_an_earlier_year_is_outdated_whatever_the_kind_of_file(self):
        files = {"Song.kt": KOTLIN_HEADER, ".claude/skills/quality/SKILL.md": "---\nname: quality\n---\n" + MARKDOWN_HEADER}
        self.assertEqual(outdated_years(list(files), files.__getitem__, 2027), list(files))

    def test_the_current_year_and_a_file_without_a_header_pass(self):
        files = {"Song.kt": KOTLIN_HEADER, "README.md": "# Campfire\n"}
        self.assertEqual(outdated_years(list(files), files.__getitem__, 2026), [])

    def test_only_the_year_of_the_header_is_moved(self):
        text = KOTLIN_HEADER.replace("\n", "\r\n") + "\n" * 20 + KOTLIN_HEADER
        self.assertEqual(with_year(text, 2027), text.replace("2017-2026", "2017-2027", 1))

    def test_a_later_year_is_never_moved_back(self):
        self.assertEqual(with_year(KOTLIN_HEADER, 2025), KOTLIN_HEADER)


if __name__ == "__main__":
    unittest.main()
