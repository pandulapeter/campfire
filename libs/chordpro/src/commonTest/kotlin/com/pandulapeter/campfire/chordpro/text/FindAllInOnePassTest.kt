/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource
import kotlin.time.measureTime

class FindAllInOnePassTest {

    private fun Sequence<MatchResult>.described() = map { match ->
        listOf(match.value, match.range, match.groupValues, match.groups.map { it?.value to it?.range }, match.next()?.range)
    }.toList()

    @Test
    fun `it finds what findAll finds - groups unmatched groups and the next match included`() {
        val regex = Regex("([A-G])(#|b)?(m)?")
        val input = "Am  F# C Gm7 Bb"
        assertEquals(regex.findAll(input).described(), regex.findAllInOnePass(input).described())
    }

    @Test
    fun `empty matches step past each other as findAll does`() {
        val regex = Regex("x*")
        val input = "axxb"
        assertEquals(regex.findAll(input).described(), regex.findAllInOnePass(input).described())
    }

    @Test
    fun `a line of many words takes time in proportion to its length`() {
        val regex = Regex("\\S+")
        val part = List(1_000) { "a" }.joinToString(" ")
        val whole = List(64_000) { "a" }.joinToString(" ")
        regex.findAllInOnePass(part).count()
        val parts = List(5) { TimeSource.Monotonic.measureTime { regex.findAllInOnePass(part).count() } }
        val wholes = List(5) { TimeSource.Monotonic.measureTime { regex.findAllInOnePass(whole).count() } }
        assertTrue(wholes.min() < parts.min() * 512, "${wholes.min()} for the whole line, ${parts.min()} for a sixty-fourth of it")
    }
}
