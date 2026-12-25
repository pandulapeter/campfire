# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from check_regexes import find_all_calls, findings, main, mixed_classes


def lines(source):
    return [line for line, _ in findings(source)]


class FindingsTest(unittest.TestCase):

    def test_a_bare_closing_brace_is_reported(self):
        self.assertEqual([1], lines('private val RULE = Regex("""\\.(\\w+)\\s*\\{([^}]*)}""")'))

    def test_a_bare_opening_brace_is_reported(self):
        self.assertEqual([1], lines('val title = Regex("{title: (.*)")'))

    def test_escaped_braces_counts_and_braces_in_a_class_are_accepted(self):
        self.assertEqual([], lines('val a = Regex("""\\{([^}]*)\\}[0-9]{1,2}x{3}y{2,}[{}]""")'))
        self.assertEqual([], lines('val b = Regex("[\\\\r\\\\n{}]+")'))

    def test_braces_of_a_property_name_or_code_point_escape_are_accepted(self):
        self.assertEqual([], lines('val p = Regex("""\\p{L}+\\P{Lu}\\N{SPACE}\\x{1F600}""")'))
        self.assertEqual([], lines('val q = Regex("\\\\p{Alpha}")'))

    def test_a_literal_with_to_regex_is_checked(self):
        self.assertEqual([1], lines('val c = """a}""".toRegex()'))
        self.assertEqual([1], lines('val c = """\n    a}\n""".trimIndent().toRegex()'))
        self.assertEqual([1], lines('val c = "a}".toPattern()'))

    def test_every_literal_of_a_concatenated_pattern_is_checked(self):
        self.assertEqual([3], lines('\n\nval d = Regex(\n    "^(a|b)" +\n        "c}$",\n    RegexOption.IGNORE_CASE,\n)'))

    def test_templates_strings_outside_a_regex_and_comments_are_not_read_as_braces(self):
        self.assertEqual([], lines('val e = Regex("""a${OTHER.pattern}b""")\nval f = "{title}"\n// Regex("}")'))

    def test_a_find_all_call_is_reported_but_not_one_in_a_comment_or_a_string(self):
        self.assertEqual([2], find_all_calls('// regex.findAll(text)\nval words = WORD.findAll(text)\nval s = ".findAll("'))

    def test_a_class_opening_with_a_colon_before_one_ending_with_it_is_reported(self):
        self.assertEqual([1], lines('val a = Regex("a[:;]|[.:]")'))
        self.assertEqual([], lines('val b = Regex("a[;:]|[.:]|[:/]")'))

    def test_a_negated_class_mixing_a_property_with_characters_is_reported(self):
        self.assertEqual([1], [line for line, _ in mixed_classes('val a = Regex("[^0-9\\\\p{L}]+")')])
        self.assertEqual([1], [line for line, _ in mixed_classes('val b = Regex("""x[^\\p{L}#]""")')])
        accepted = 'val c = Regex("[^\\\\p{Nd}\\\\p{L}][^0-9][0-9\\\\p{L}](?!\\\\p{L})[^#]")'
        self.assertEqual([], mixed_classes(accepted))

    def test_a_path_missing_from_the_working_tree_is_skipped(self):
        self.assertEqual(0, main(["does/not/exist.kt"]))


if __name__ == "__main__":
    unittest.main()
