# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from check_list_removals import findings


def lines(source):
    return [line for line, _ in findings(source)]


class FindingsTest(unittest.TestCase):

    def test_a_call_on_a_list_is_reported(self):
        self.assertEqual([2], lines("val colors = mutableListOf<Int>()\ncolors.removeLast()"))
        self.assertEqual([1], lines("stack?.removeFirst()"))

    def test_a_call_on_an_unnamed_receiver_is_reported(self):
        self.assertEqual([1, 2], lines("items().removeLast()\nitems.apply { removeFirst() }"))

    def test_a_call_on_an_array_deque_is_accepted(self):
        self.assertEqual([], lines("private val recent = ArrayDeque<Int>()\nrecent.removeFirst()"))
        self.assertEqual([], lines("fun trim(recent: ArrayDeque<Int>) = recent.removeLast()"))

    def test_the_safe_calls_comments_and_strings_are_accepted(self):
        self.assertEqual([], lines('colors.removeLastOrNull()\n// colors.removeLast()\nval s = "colors.removeLast()"'))


if __name__ == "__main__":
    unittest.main()
