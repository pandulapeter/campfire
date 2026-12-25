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
        assertStaff("G|\u20132\u2013|\nD|\u20140\u2014|\nA|-3-|", written = "G|-2-|\nD|-0-|\nA|-3-|")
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
    fun `a staff right under its heading closes up too`() {
        val song = convert("Am      C\nThe river runs\n\n[Solo]\nD---2--0\n\nA-------\n\nF-3-----")
        assertTrue("{start_of_tab}\nD---2--0\nA-------\nF-3-----\n{end_of_tab}" in song, song)
    }

    @Test
    fun `a string torn from its staff by blank lines goes back where the song holds that staff whole`() {
        val whole = "e|--0--|\nB|--1--|\nG|--0--|\nD|--2--|\nA|--3--|\nE|-----|"
        val torn = "e|--3--|\nB|--0--|\nG|--0--|\nD|--0--|\nA|--2--|\n\n\nE|--3--|"
        val song = convert("Am      C\nThe river runs\n\n$whole\n\n\n\n$torn")
        assertEquals(2, song.split("{start_of_tab}").size - 1, song)
        assertTrue("A|--2--|\nE|--3--|\n{end_of_tab}" in song, song)
        val bass = convert("Am      C\nThe river runs\n\nG|--0--|\nD|--2--|\nA|--3--|\nE|-----|\n\n\n\nG|--0--|\nD|--0--|\nA|--2--|\n\nE|--3--|")
        assertTrue("A|--2--|\nE|--3--|\n{end_of_tab}" in bass, bass)
        val alone = convert("Am      C\nThe river runs\n\n$torn")
        assertTrue("A|--2--|\n{end_of_tab}" in alone, alone)
    }

    @Test
    fun `two whole staves stay two where the song also sets two with no line between them`() {
        val staff = "e|--0--|\nB|--1--|\nG|--0--|\nD|--2--|\nA|--3--|\nE|-----|"
        val song = convert("Am      C\nThe river runs\n\n$staff\n$staff\n\n$staff\n\n$staff")
        assertEquals(3, song.split("{start_of_tab}").size - 1, song)
    }

    @Test
    fun `strings with words on them are the staff they touch and a sung line under it is not`() {
        assertStaff("e|--0--0--2--|\nB|--1--1--3--|\nG|--5-SLIDE--7--|")
        assertStaff("e|--0--0--2----|\nB|--FILL--FILL--|\nG|--FILL--FILL--|\nD|--2--0--------|")
        assertStaff("e---0--2------\nB---1--3------\nG----slide----")
        assertStaff("-----0---\n---1---1-\n---------")
        assertStaff("e|--0--2--|\nB|--1--3--|\n- - - - - -")
        val song = convert("e|--0--2--|\nB|--1-----|\nA-ha, so long\nAm      C\nBeside the mill")
        assertTrue("{end_of_tab}\nA-ha, so long" in song, song)
        val held = convert("e|--0--2--|\nB|--1-----|\nO-----h baby yeah\nAm      C\nBeside the mill")
        assertTrue("{end_of_tab}\nO-----h baby yeah" in held, held)
    }

    @Test
    fun `two strings of one length are a staff however a site names them`() {
        assertStaff("3:------------9~-|\n4:-7--9--9-7-9---|")
        assertStaff("3-rd(G) |-----1--0--|\n4-th(D) |-0--0------|")
    }

    @Test
    fun `a long string alone is a tab and a chord held for its beats is not`() {
        assertStaff("E|-9-10-10-12-13-14-12-9-|")
        val song = convert("Am      C\nThe river runs\n\n1||--------\n2||--3---1\n3||------2-\n\nThe mill stands still\n\n1||-9-10-10-12-13-14-12-9-")
        assertTrue("{start_of_tab}\n1||-9-10-10-12-13-14-12-9-\n{end_of_tab}" in song, song)
        assertNoStaff("D-x-x-0-2-3-2 / x-5-7-7-7-5")
        assertNoStaff("E---3---3")
        assertNoStaff("E---------------- x2")
        assertNoStaff("E------- x2")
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
    fun `the ends a page wrapped under a staff go back behind their strings`() {
        val joined = "{start_of_tab}\ne|--0--2----|\nB|--1-----0-|\nG|--------|\n{end_of_tab}"
        val under = convert("Am      C\nThe river runs\n\ne|--0--2--\nB|--1-----\nG|------\n--|\n0-|\n--|\n\nBeside the mill")
        assertTrue(joined in under, under)
    }

    @Test
    fun `scraps that are no end of each string stay where they are`() {
        val closed = convert("Am      C\nThe river runs\n\ne|--0--|\nB|--1--|\nG|--0--|\n--|\n--|\n--|")
        assertTrue("{end_of_tab}\n--|\n--|\n--|" in closed, closed)
        val fewer = convert("Am      C\nThe river runs\n\ne|--0---\nB|--1---\nG|--0---\n--|\n--|")
        assertTrue("{end_of_tab}\n--|\n--|" in fewer, fewer)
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

    @Test
    fun `every row over a staff up to its chord names is the staff’s`() {
        assertStaff("  G      D\n 4/4\n  Gtr I\ne|--0--2--|\nB|--1--3--|")
        assertStaff("C       G/B     Am    Let Ring Out\ne|--0-------2-----3--|\nB|--1-------3-----1--|")
        assertStaff("e|--0--|\nB|--1--|\n|Guitar I\ne|--2--|\nB|--3--|")
        assertStaff("Am      C\nRun away\n1 2 3 4\ne|--0--2--|\nB|--1--3--|")
    }

    @Test
    fun `a lyric and a detail over a staff and the chords under it are not the staff’s`() {
        fun assertApart(text: String) = convert("Am      C\nThe river runs\n\n$text").let { song ->
            assertTrue("{start_of_tab}\ne|--0--2--|\nB|--1--3--|\n{end_of_tab}" in song, song)
        }
        assertApart("Am      C\nRun away\ne|--0--2--|\nB|--1--3--|")
        assertApart("G         C\n||: The river runs :|| ||: Beside the mill :||\ne|--0--2--|\nB|--1--3--|")
        assertApart("Tempo: 90\ne|--0--2--|\nB|--1--3--|")
        assertApart("e|--0--2--|\nB|--1--3--|\nAm      C\n\nBeside the mill")
    }
}
