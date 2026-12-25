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
import kotlin.test.assertTrue

/** Which chorus headings call for the chorus and which head its words, as [ChordSheetChorusCalls] tells them apart. */
class ChordSheetChorusCallsTest {

    private val river = "C      G\nThe river runs away\nC      G\nAnd takes the boat along"
    private val mill = "C      G\nThe mill is old and grey\nC      G\nAnd turns the whole day long"
    private val ferry = "C      G\nThe ferry waits below\nC      G\nAnd nobody will come"
    private val sing = "F      C\nOh sing it to the shore\nF      C\nOh sing it to the sea"

    private fun converted(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    private fun count(text: String, part: String) = text.split(part).size - 1

    @Test
    fun `a chorus written after two verses under a heading set apart keeps its section`() {
        val song = converted("$river\n\n$mill\n\nRefrão\n\n$sing\n\n$ferry\n\nRefrão")
        assertEquals(1, count(song, "{start_of_chorus: Refrão}"), song)
        assertTrue("{start_of_chorus: Refrão}\n\n[F]Oh sing" in song, song)
        assertEquals(1, count(song, "{chorus}"), song)
    }

    @Test
    fun `a bare label calls for the chorus labelled on its own first line`() {
        val song = converted("$river\n\ncho: Oh sing it to the shore\nOh sing it to the sea\n\n$mill\n\ncho:\n\n$ferry\n\ncho:")
        assertEquals(2, count(song, "{chorus}"), song)
        assertTrue("{start_of_chorus: cho}\nOh sing it to the shore\nOh sing it to the sea\n{end_of_chorus}" in song, song)
        assertEquals(1, count(song, "start_of_chorus"), song)
    }

    @Test
    fun `a heading without the colon the chorus was headed with calls for it over a verse`() {
        val song = converted("$river\n\nChorus:\n$sing\n\n$mill\n\nChorus\n$ferry\n\nChorus")
        assertEquals(1, count(song, "{start_of_chorus: Chorus}"), song)
        assertEquals(2, count(song, "{chorus}"), song)
    }

    @Test
    fun `a heading over a numbered verse has nothing under it`() {
        val song = converted("1.\n$river\n\nChorus:\n$sing\n\n2.\n$mill\n\nChorus:\n\n3.\n$ferry\n\nChorus:")
        assertEquals(1, count(song, "start_of_chorus"), song)
        assertEquals(2, count(song, "{chorus}"), song)
        assertTrue("{start_of_verse: 3}" in song, song)
    }

    @Test
    fun `a chorus whose words change is written out under a heading that stands as the first did`() {
        val song = converted("$river\n\nChorus:\n$sing\n\n$mill\n\nChorus:\n$ferry")
        assertEquals(2, count(song, "{start_of_chorus: Chorus}"), song)
    }

    @Test
    fun `a chorus called for before a solo stays a call`() {
        val tab = "e|--0--2--3--|\nB|--1--3--5--|\nG|--0--2--4--|"
        val song = converted("[Verse 1]\n$river\n\n[Chorus]\n$sing\n\n[Chorus]\n\n[Solo]\n$tab\n\n[Verse 2]\n$mill")
        assertEquals(1, count(song, "{chorus}"), song)
        assertTrue("{start_of_solo: Solo}" in song, song)
    }

    @Test
    fun `a last chorus with changed words in a song that heads its verses is written out though its heading has no colon`() {
        val song = converted("Verse 1:\n$river\n\nChorus:\n$sing\n\nVerse 2:\n$mill\n\nChorus\n$ferry")
        assertTrue("{start_of_chorus: Chorus}" in song.substringAfter("{start_of_verse: Verse 2}"), song)
        assertTrue("{chorus}" !in song, song)
    }

    @Test
    fun `a heading in dots calls for a chorus printed under no heading`() {
        val song = converted("$river\n\n$sing\n\n$mill\n\nCoro. . .\n\n$ferry\n\nCoro. . .")
        assertEquals(2, count(song, "{chorus}"), song)
        assertTrue("start_of_chorus" !in song, song)
    }

    @Test
    fun `a bare label closing a verse calls for the chorus though none was written before`() {
        for (label in listOf("®", "R", "Refrain")) {
            val song = converted("$river\n$label\n\nThe mill is old and grey\nAnd turns the whole day long\n$label\n\nThe ferry waits below\nAnd nobody will come\n$label")
            assertEquals(3, count(song, "{chorus}"), song)
            assertTrue("start_of_chorus" !in song && "{chorus}\n\nThe mill is old" in song, song)
        }
    }

    @Test
    fun `a heading closing a verse heads the words under it that have chords of their own`() {
        val song = converted("$river\nRefrain\n\n$sing\n\nThe mill is old and grey\nAnd turns the whole day long\nRefrain")
        assertTrue("{start_of_chorus: Refrain}\n\n[F]Oh sing" in song, song)
        assertEquals(1, count(song, "{chorus}"), song)
    }

    @Test
    fun `a heading under a verse with its words right under it or with a colon heads them`() {
        for (heading in listOf("Refrain\n", "Refrain:\n\n")) {
            val song = converted("$river\n${heading}Oh sing it to the shore\nOh sing it to the sea\n\n$mill")
            assertEquals(1, count(song, "{start_of_chorus: Refrain}"), song)
            assertTrue("{chorus}" !in song, song)
        }
    }

    @Test
    fun `a heading under a detail or under a headed or numbered verse heads the words apart from it`() {
        for (before in listOf("Tuning: E A D G B E", "Verse 1:\n$river", "1. The river runs away\nAnd takes the boat along\n\n2. The mill is old and grey\nAnd turns the whole day long")) {
            val song = converted("$before\n[Chorus]\n\nOh sing it to the shore\nOh sing it to the sea\n\n$mill")
            assertEquals(1, count(song, "{start_of_chorus: Chorus}"), song)
            assertTrue("{chorus}" !in song, song)
        }
    }

    @Test
    fun `a heading holding the chorus’s words over a numbered verse calls for no chorus`() {
        val song = converted("1.\n$river\n\nRef.: /: Oh sing it to the shore :/\n\n2.\n$mill\n\n3.\n$ferry")
        assertTrue("{chorus" !in song && "Oh sing it" in song, song)
    }
}
