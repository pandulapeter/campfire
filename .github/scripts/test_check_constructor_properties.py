# This file is part of Campfire.
# Copyright (c) Pandula Péter 2017-2026.
# https://github.com/pandulapeter/campfire
#
# This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
# If a copy of the MPL was not distributed with this file, You can obtain one at
# https://mozilla.org/MPL/2.0/.

import unittest

from check_constructor_properties import findings


def flagged(source, named_elsewhere=False):
    return [line.split("`")[1] for line in findings("A.kt", source, lambda name: named_elsewhere)]


class FindingsTest(unittest.TestCase):

    def test_a_property_read_only_by_an_initializer_is_reported(self):
        self.assertEqual(["a"], flagged("class A(private val a: Int) {\n    private val b = a + 1\n}"))

    def test_a_property_read_only_by_an_init_block_is_reported_even_inside_a_control_flow_block(self):
        source = "class A(private val a: Int) {\n    init {\n        if (a > 0) {\n            println(a)\n        }\n    }\n}"
        self.assertEqual(["a"], flagged(source))

    def test_a_property_passed_only_to_the_supertype_is_reported(self):
        self.assertEqual(["a"], flagged("class A(private val a: Int) : B(a)"))

    def test_a_property_read_by_a_function_is_kept(self):
        self.assertEqual([], flagged("class A(private val a: Int) {\n    fun b() = a\n}"))

    def test_a_property_read_by_a_lambda_in_an_initializer_is_kept(self):
        self.assertEqual([], flagged("class A(private val a: Int) {\n    private val b = lazy { a }\n}"))

    def test_a_property_read_by_a_getter_is_kept(self):
        self.assertEqual([], flagged("class A(private val a: Int) {\n    val b: Int\n        get() = a\n}"))

    def test_a_property_read_by_a_string_template_in_a_function_is_kept(self):
        self.assertEqual([], flagged('class A(private val a: String) {\n    fun b() = "Read $a."\n}'))

    def test_a_property_read_through_a_dot_in_the_same_file_is_kept(self):
        self.assertEqual([], flagged("class A(val a: Int)\n\nfun b(x: A) = x.a"))

    def test_a_property_delegated_to_is_kept(self):
        self.assertEqual([], flagged("class A(private val a: List<Int>) : List<Int> by a"))

    def test_a_property_named_only_in_a_comment_or_a_string_is_reported(self):
        source = 'class A(private val a: Int) {\n    // fun b() = a\n    fun c() = "a"\n}'
        self.assertEqual(["a"], flagged(source))

    def test_an_apostrophe_in_a_backticked_name_opens_no_character_literal(self):
        source = "class A(private val a: Int) {\n    fun `it's read`() = a\n}"
        self.assertEqual([], flagged(source))

    def test_a_property_other_files_may_read_is_kept_unless_it_is_private(self):
        self.assertEqual([], flagged("class A(val a: Int)", named_elsewhere=True))
        self.assertEqual(["a"], flagged("class A(private val a: Int)", named_elsewhere=True))

    def test_classes_and_parameters_that_need_a_property_are_left_alone(self):
        self.assertEqual([], flagged("data class A(val a: Int)"))
        self.assertEqual([], flagged("class A(override val a: Int) : B"))
        self.assertEqual([], flagged("class A(@Transient private val a: Int)"))

    def test_plain_parameters_are_never_reported(self):
        self.assertEqual([], flagged("class A(a: Int) {\n    private val b = a\n}"))


if __name__ == "__main__":
    unittest.main()
