/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordSheetStavesTest {
    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** [staff] under a verse, which has to come back whole and as [written]. */
    private fun assertStaff(staff: String, written: String = staff) {
        val song = convert("Am      C\nThe river runs\n\n$staff\n\nAm      C\nBeside the mill")
        assertTrue("{start_of_tab}\n$written\n{end_of_tab}" in song, song)
    }

    private fun assertNoStaff(text: String) = convert("Am      C\nThe river runs\n\n$text").let { assertFalse("{start_of_tab}" in it, it) }

    @Test
    fun `a staff that names no string is a tab whether its lines open with a bar or a dash`() {
        assertStaff("-----0---|--3-\n---1---1-|----\n---------|--0-")
        assertStaff("-----0---\n---1---1-\n--2------\n-3-------")
    }

    @Test
    fun `strings named in a way of the site’s own are a staff`() {
        assertStaff("E:--3--5--|\nB:--3--3--|\nG:--------|")
        assertStaff("1||--------\n2||--3---1\n3||------2-")
        assertStaff("III(G)-|--0--2--|\nIV(D) -|--------|\nV(A)  -|--3-----|")
        assertStaff("B/----3-3--\nG/-0-0-----\nD/---------")
    }

    @Test
    fun `one string with an odd mark on it does not cut its staff in two`() {
        assertStaff("e|---0--------|\nB|---#1#------|\nG|--5-slide--7|\nD|------------|")
        assertStaff("e|--|  |----|\nB|--|Em|----|\nG|--|  |-2--|")
    }

    @Test
    fun `a staff drawn with long dashes is a tab written with hyphens`() {
        assertStaff("G|\u2014\u2014\u20142\u2014\u2014|\nD|\u2014\u20140\u2014\u2014\u2014|", written = "G|---2--|\nD|--0---|")
        assertStaff("D\u2212\u2212\u22122\u2212\u22120\nA\u2212\u2212\u2212\u2212\u2212\u2212\u2212", written = "D---2--0\nA-------")
    }

    @Test
    fun `a staff whose every string stands alone closes up`() {
        assertStaff("D---2--0\n\nA-------\n\nF-3-----", written = "D---2--0\nA-------\nF-3-----")
    }

    @Test
    fun `staves a wider gap apart stay two`() {
        val song = convert("Am      C\nThe river runs\n\n\n\nD---2--0\n\nA-------\n\nF-3-----\n\n\n\nD---4--0\n\nA-------\n\nF-1-----")
        assertEquals(2, song.split("{start_of_tab}").size - 1, song)
        assertTrue("D---2--0\nA-------\nF-3-----\n{end_of_tab}" in song, song)
    }

    @Test
    fun `a string dense with bends and marks does not cut a staff that opens each line with a bar`() {
        assertStaff("|-----------|\n|-7(7)b7.5--b9==(7)r|\n|-----------|\n|-5-7-------|")
    }

    @Test
    fun `short strings and a note far from the last bar are a staff`() {
        assertStaff("|--3|\n|--0|\n|--0|\n|--2|")
        assertStaff("|--0--2--|\n|--1--1--|" + " ".repeat(20) + "repeat\n|--------|\n|--3-----|")
    }

    @Test
    fun `strings a site opens with a hash stay the text they are`() {
        val song = convert("Am      C\nThe river runs\n\n# A|-2--2-|\n# E|----3-|\n# C|-0----|")
        assertFalse("\n#" in song, song)
    }

    @Test
    fun `the wrapped ends of strings and a time and a mark beside one string alone are no part of a staff`() {
        assertTrue("{end_of_tab}\n--|\n--|" in convert("Am      C\nThe river runs\n\ne|--0--2--\nB|--1-----\n--|\n--|"))
        assertNoStaff("6      7\ng|--0--2--|\n\u2193  \u2193")
        assertTrue("0:24\n{start_of_tab}" in convert("Am      C\nThe river runs\n\n0:24\ne|--0--2--|\nB|--1-----|"))
    }

    @Test
    fun `rules and tables and held words and dashed beats are no staff`() {
        assertNoStaff("--------\n--------\n--------")
        assertNoStaff("bella--------\n(clap)-(clap)-\nbella--------")
        assertNoStaff("A - - -\nE - - -\nA - - -")
        assertNoStaff("| Part | Bars |\n|------|------|\n| One  | 12   |")
        assertNoStaff("|-------|-------|\n| 1 - 2 | 3 - 4 |\n|-------|-------|")
        assertNoStaff("Am: x-0-2-2-1-0\nDm: x-x-0-2-3-1\nEm: 0-2-2-0-0-0")
    }

    @Test
    fun `a dash in the words stays as long as it is written`() {
        val song = convert("Am      C\nThe river\u2014\u2014\u2014runs\n\u2014\u2014\u2014\u2014\nBeside the mill")
        assertTrue("r\u2014\u2014\u2014runs" in song, song)
    }

    @Test
    fun `rows of marks against a staff are its own and a lyric under it is not`() {
        assertStaff("    Q  E  E   Q\ne|--0--2--3---0--|\nB|--1-----------|\n    \u2193  \u2193  \u2191   \u2193")
        val song = convert("e|--0--2--|\nB|--1-----|\nThe river runs\nAm      C\nBeside the mill")
        assertTrue("{end_of_tab}\nThe river runs" in song, song)
    }
}
