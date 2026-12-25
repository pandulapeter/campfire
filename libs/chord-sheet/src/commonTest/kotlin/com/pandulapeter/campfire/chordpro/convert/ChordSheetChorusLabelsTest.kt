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

/** The choruses labelled on their own first line, and the sections they open. */
class ChordSheetChorusLabelsTest {

    private fun converted(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text)).single()

    /** The lines of [texts] that open a chorus with its label, each with the line that chorus ends before. */
    private fun ends(vararg texts: String, verseNumbers: Set<Int> = emptySet(), italic: Set<Int> = emptySet(), withoutLook: Set<Int> = emptySet(), unlabelled: Set<Int> = emptySet()): Map<Int, Int> {
        val kinds = texts.map { if (it.isEmpty()) LineKind.BLANK else if (it.startsWith("C  ")) LineKind.CHORD else if (it.endsWith(":")) LineKind.SECTION else LineKind.LYRIC }
        return ChordSheetChorusLabels.of(
            lines = texts.map { Rendered(it, DoubleArray(it.length) { at -> at.toDouble() }, ChordSheet.Line(emptyList())) },
            kinds = kinds,
            types = texts.map { text -> text.lowercase().removeSuffix(":").takeIf { text.endsWith(":") } },
            verseNumbers = verseNumbers,
            looks = kinds.mapIndexed { at, kind -> if (kind == LineKind.LYRIC && at !in withoutLook) ChordSheetLook(isBold = false, isItalic = at in italic, left = 0.0, size = 10.0) else null },
            unlabelled = unlabelled,
        ).mapValues { it.value.until }
    }

    private fun labelled(vararg texts: String, verseNumbers: Set<Int> = emptySet()) = ends(*texts, verseNumbers = verseNumbers).keys

    @Test
    fun `a label is a chorus’s name with a colon or with a stop where no lyric opens so`() {
        listOf("Ref.: Sing it out", "Refrén. Sing it out", "Coro: Sing it out", "cho: Sing it out", "R: Sing it out", "®: Sing it out").forEach { assertEquals(setOf(2), labelled("The river runs", "", it), it) }
        listOf("Coro. Sing it out", "Chords: Sing it out", "Bride: Sing it out", "Ref: 3x", "R. Sing it out", "Chorus of angels: sing").forEach { assertEquals(emptySet(), labelled("The river runs", "", it), it) }
    }

    @Test
    fun `a stop before a small letter or a comma ends a label only where the label is small too`() {
        listOf("R. zze: Sing it out", "Ref. vége: Sing it out", "Ref., solo Sing it out").forEach { assertEquals(emptySet(), labelled("1. The river runs", "", it, verseNumbers = setOf(0)), it) }
        assertEquals(setOf(2), labelled("1. The river runs", "", "ref. sing it out", verseNumbers = setOf(0)))
    }

    @Test
    fun `a label holds the number typed after its stop`() {
        listOf("Ref.1 Sing it out", "Refr.2: Sing it out", "Ref. 1: Sing it out", "Ref. I : Sing it out", "Ref.;Sing it out").forEach { text ->
            val song = converted("C   G\nThe river runs away\n\n$text\nSing it loud")
            assertTrue("}\nSing it out\nSing it loud\n{end_of_chorus}" in song, song)
        }
    }

    @Test
    fun `a labelled chorus ends at the first number or blank line under it`() {
        assertEquals(mapOf(1 to 3), ends("1. The river runs away", "Ref.: Sing it to the shore", "Sing it to the sea", "2.The mill is old", "", "3. The ferry waits"))
        assertEquals(mapOf(1 to 2), ends("1. The river runs away", "Ref.: Sing it to the shore", "C  G", "2. The mill is old"))
        assertEquals(mapOf(2 to 4), ends("The river runs away", "", "Ref.: Sing it to the shore", "Sing it to the sea", "", "The mill is old"))
    }

    @Test
    fun `a labelled chorus keeps its alternative last lines numbered in parentheses`() {
        val song = converted("Road\n\nC   G   Am\n\n1. The river runs away\nAnd takes the boat\n\nR: Sing it to the shore\nSing it out\n(1) by the river\n(2) by the sea\n\n2. The mill is old\nAnd turns all day")
        assertTrue("Sing it out\n(1) by the river\n(2) by the sea\n{end_of_chorus}" in song, song)
    }

    @Test
    fun `a labelled chorus ends at a verse the song numbers in parentheses`() {
        assertEquals(mapOf(2 to 4), ends("(1) The river runs", "And takes the boat", "Ref.: Sing it to the shore", "Sing it to the sea", "(2) The mill is old", "And turns all day", verseNumbers = setOf(0, 4)))
    }

    @Test
    fun `a label is a word of the lyric where nothing shows the line its chorus ends at`() {
        assertEquals(emptyMap(), ends("The river runs away", "Ref.: Sing it to the shore", "Sing it to the sea", "The mill is old"))
        assertEquals(emptyMap(), ends("The river runs away", "Ref.: Sing it to the shore", "Sing it to the sea", "The mill is old", ""))
    }

    @Test
    fun `a labelled chorus goes on over the blank lines of a song whose every line stands apart`() {
        val song = arrayOf("C  G", "The river runs away", "", "C  G", "R: Sing it to the shore", "", "C  G", "Sing it to the sea", "", "The mill is old", "And turns all day")
        assertEquals(mapOf(4 to 8), ends(*song))
    }

    @Test
    fun `a sheet stands apart line by line though its first line stands right under the title`() {
        val song = arrayOf("Road", "C  G", "The river runs away", "", "C  G", "R: Sing it to the shore", "", "C  G", "Sing it to the sea", "", "The mill is old", "And turns all day")
        assertEquals(mapOf(5 to 9), ends(*song, withoutLook = setOf(0)))
    }

    @Test
    fun `the last lines of stanzas make no sheet that stands apart line by line`() {
        val song = arrayOf("C  G", "The river runs away", "C  G", "And takes the boat", "", "C  G", "Ref: Sing it to the shore", "", "C  G", "The mill is old", "", "The ferry waits below", "And nobody will come")
        assertEquals(mapOf(6 to 7), ends(*song))
    }

    @Test
    fun `a label is a word of the lyric where a verse spaced as its chorus may follow it`() {
        val song = arrayOf("C  G", "The river runs away", "", "C  G", "R: Sing it to the shore", "", "C  G", "Sing it to the sea", "", "C  G", "The mill is old")
        assertEquals(emptyMap(), ends(*song))
        assertEquals(emptyMap(), ends(*song, ""))
        assertEquals(mapOf(12 to 13), ends(*song, "", "R: Sing it to the hill"))
        assertEquals(emptyMap(), ends(*song, "", "Bridge:", "C  G", "Far away now"))
        assertEquals(emptyMap(), ends(*song, "Bridge:", "C  G", "Far away now"))
        assertEquals(mapOf(4 to 11), ends(*song, "", "Verse:", "C  G", "Far away now"))
    }

    @Test
    fun `a label opening a song whose every line stands apart is a word of the lyric since the first verse may follow unmarked`() {
        val song = arrayOf("C  G", "R: Sing it to the shore", "", "C  G", "Sing it to the sea", "", "C  G", "The river runs away", "")
        assertEquals(emptyMap(), ends(*song, "The mill is old", "And turns all day"))
        assertEquals(emptyMap(), ends(*song, "2. The mill is old", "And turns all day"))
    }

    @Test
    fun `a labelled chorus goes on over a blank line to a second stanza set in its type`() {
        val song = arrayOf("The river runs away", "", "Ref.: Sing it to the shore", "Sing it to the sea", "", "Sing it to the hill", "Sing it to the wood", "", "The mill is old")
        assertEquals(mapOf(2 to 7), ends(*song, italic = setOf(3, 5, 6), unlabelled = setOf(5)))
        assertEquals(mapOf(2 to 4), ends(*song))
        val wrapped = arrayOf("The river runs away", "", "Ref.: Sing it to the shore", "Sing it to the sea", "and to the wind", "", "Sing it to the hill", "Sing it to the wood", "", "The mill is old")
        assertEquals(mapOf(2 to 8), ends(*wrapped, italic = setOf(3, 6, 7), withoutLook = setOf(4), unlabelled = setOf(6)))
    }

    @Test
    fun `a letter with a stop is a label among numbered verses or beside a second one`() {
        assertEquals(setOf(1), labelled("1. The river runs", "R. Sing it out", verseNumbers = setOf(0)))
        assertEquals(setOf(0, 4), labelled("R. Sing it out", "", "The river runs", "", "R. Sing it out"))
    }

    @Test
    fun `a letter with a colon among a tune’s other fields is no label`() {
        assertEquals(emptySet(), labelled("R: Jig in the morning", "M: Six and eight"))
    }

    @Test
    fun `labels on lines nothing parts open no chorus since nothing shows where one ends`() {
        assertEquals(emptySet(), labelled("Ref. Sing it out", "The river runs away", "Ref. Sing it out", "The mill is old"))
    }

    @Test
    fun `a labelled chorus ends at its blank line and a numbered verse beside it at its own`() {
        val song = converted("Road\n\nC   G   Am\n\n1. The river runs away\nAnd takes the boat\n\nB: The ferry waits below\nAnd nobody comes\n\nR: Sing it to the shore\nSing it to the sea\n\n2. The mill is old\nAnd turns all day")
        assertTrue("{start_of_verse: 1}\nThe river runs away\nAnd takes the boat\n{end_of_verse}\n\nB: The ferry" in song, song)
        assertTrue("{start_of_chorus: R}\nSing it to the shore\nSing it to the sea\n{end_of_chorus}\n\n{start_of_verse: 2}" in song, song)
    }

    @Test
    fun `a second labelled chorus with words of its own is written out`() {
        val song = converted("C   G\nThe river runs away\n\nR: Sing it to the shore\nSing it to the sea\n\nC   G\nThe mill is old\n\nR: Sing it to the hill\nSing it to the wood")
        assertEquals(3, song.split("{start_of_chorus: R}").size, song)
        assertTrue("{chorus" !in song, song)
    }

    @Test
    fun `a bare sign for the chorus calls for the one it labelled`() {
        val song = converted("C   G\nThe river runs away\n\n®: Sing it to the shore\nSing it to the sea\n\nC   G\nThe mill is old\n\n®:\n\nC   G\nThe ferry waits below\n\n®:")
        assertEquals(3, song.split("{chorus}").size, song)
        assertTrue("{chorus}\n\n[C]The" in song, song)
    }

    @Test
    fun `a labelled chorus right under the title is no artist`() {
        val song = converted("Lantern Road by Night\nRef.: Down the road\n\nAm       C\nThe river runs along")

        assertTrue("{start_of_chorus: Ref.}\nDown the road\n{end_of_chorus}" in song, song)
        assertFalse("{artist" in song, song)
    }

    @Test
    fun `the chords over a labelled line stand in its chorus`() {
        val song = converted("C   G\nThe river runs away\n\n   F    C\nR: Sing it to the shore\nSing it to the sea")
        assertTrue("{start_of_chorus: R}\n[F]Sing [C]it to the shore" in song, song)
    }
}
