/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.data.formats.musicxml.MusicXmlScore.Companion.TICKS_PER_QUARTER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What is read of a score; what it sounds like once written is `MusicXmlPerformanceTest`'s. */
class MusicXmlReaderTest {

    @Test
    fun `a score is told by its root element past the declarations before it`() {
        assertTrue(MusicXmlReader.isScore("\uFEFF<?xml version=\"1.0\"?>\n<!-- made by hand -->\n<!DOCTYPE score-partwise PUBLIC \"a\" \"b\">\n<score-partwise version=\"4.0\">"))
        assertTrue(MusicXmlReader.isScore("<score-timewise>"))
        assertFalse(MusicXmlReader.isScore("<song><title>score-partwise</title></song>"))
        assertFalse(MusicXmlReader.isScore("{title: A song about a <score-partwise>}"))
    }

    @Test
    fun `a chord’s notes share their first one’s place and later voices start over after a backup`() {
        val measure = measureOf("$DIVISIONS${note("C")}${note("E", "<chord/>")}${note("D")}<backup><duration>2</duration></backup>${note("G", voice = "2")}")

        assertEquals(listOf("CE" to 0, "G" to 0, "D" to TICKS_PER_QUARTER), measure.notes.sortedBy { it.onset }.map { note -> note.pitches.joinToString("") { "${it.step}" } to note.onset })
    }

    @Test
    fun `a score by measures reads as the same score by parts`() {
        val attributes = "$DIVISIONS${note("C")}"
        val partwise = read("<score-partwise>$PARTS<part id=\"P1\"><measure number=\"1\">$attributes</measure><measure number=\"2\">${note("D")}</measure></part></score-partwise>")
        val timewise = read("<score-timewise>$PARTS<measure number=\"1\"><part id=\"P1\">$attributes</part></measure><measure number=\"2\"><part id=\"P1\">${note("D")}</part></measure></score-timewise>")

        assertEquals(abcOf(partwise), abcOf(timewise))
    }

    @Test
    fun `every kind of chord is one the app reads`() {
        MusicXmlChordNames.SUFFIXES.forEach { (kind, suffix) -> assertTrue(ChordProChordNames.isChordName("C$suffix"), "$kind: C$suffix") }
    }

    @Test
    fun `a chord keeps its bass and its added notes`() {
        val harmony = "<harmony><root><root-step>B</root-step><root-alter>-1</root-alter></root><kind>dominant</kind><bass><bass-step>A</bass-step><bass-alter>-1</bass-alter></bass></harmony>"

        assertEquals("Bb7/Ab", measureOf(DIVISIONS + harmony + note("C")).chords.single().name)
    }

    @Test
    fun `chords written over one note share its time`() {
        fun harmony(step: String) = "<harmony><root><root-step>$step</root-step></root><kind>major</kind></harmony>"
        val long = note("C").replace("<duration>1<", "<duration>4<")

        val chords = measureOf(DIVISIONS + harmony("C") + harmony("F") + long).chords
        assertEquals(listOf("C", "F"), chords.map { it.name })
        assertEquals(measureOf(DIVISIONS + note("C") + note("C") + harmony("F") + note("C")).chords.single().onset, chords.last().onset)
    }

    @Test
    fun `a chord written twice over one note is there once`() {
        val harmony = "<harmony><root><root-step>C</root-step></root><kind>major</kind></harmony>"

        assertEquals(listOf("C"), measureOf(DIVISIONS + harmony + harmony + note("C").replace("<duration>1<", "<duration>4<")).chords.map { it.name })
    }

    @Test
    fun `a chord printed with a symbol is named by its kind`() {
        fun nameOf(kind: String) = measureOf("$DIVISIONS<harmony><root><root-step>C</root-step></root>$kind</harmony>${note("C")}").chords.single().name

        assertEquals("Cmaj7", nameOf("<kind use-symbols=\"yes\" text=\"7\">major-seventh</kind>"))
        assertEquals("Cm7b5", nameOf("<kind use-symbols=\"yes\" text=\"7\">half-diminished</kind>"))
        assertEquals("Cmin7", nameOf("<kind text=\"min7\">minor-seventh</kind>"))
        // A kind with no name of its own has only the text.
        assertEquals("C7sus4", nameOf("<kind use-symbols=\"yes\" text=\"7sus4\">other</kind>"))
    }

    @Test
    fun `a chord over a transposing part is written as it sounds`() {
        val transpose = DIVISIONS.replace("</attributes>", "<transpose><diatonic>-1</diatonic><chromatic>-2</chromatic></transpose></attributes>")
        val harmony = "<harmony><root><root-step>D</root-step></root><kind>major</kind></harmony>"

        assertEquals("C", measureOf(transpose + harmony + note("D")).chords.single().name)
    }

    @Test
    fun `a staccato note a slur starts on keeps its dot`() {
        val start = note("C").replace("</note>", "<notations><slur type=\"start\"/><articulations><staccato/></articulations></notations></note>")
        val stop = note("D").replace("</note>", "<notations><slur type=\"stop\"/></notations></note>")

        assertTrue("(.C2 D2)" in abcOf(read(scoreOf(DIVISIONS + start + stop))))
    }

    @Test
    fun `a silent bar is a rest of its own length where the score names no meter`() {
        fun abcOf(attributes: String) = abcOf(
            read(
                "<score-partwise><part-list><score-part id=\"P1\"/><score-part id=\"P2\"/></part-list>" +
                    "<part id=\"P1\"><measure number=\"1\">$attributes${note("C").repeat(4)}</measure><measure number=\"2\">${note("D").repeat(4)}</measure></part>" +
                    "<part id=\"P2\"><measure number=\"1\">$DIVISIONS</measure><measure number=\"2\">${note("E").repeat(4)}</measure></part></score-partwise>",
            ),
        )

        assertFalse('Z' in abcOf(DIVISIONS))
        assertTrue('Z' in abcOf(DIVISIONS.replace("</attributes>", "<time><beats>4</beats><beat-type>4</beat-type></time></attributes>")))
    }

    @Test
    fun `a broken or empty score is none and one of no known numbers does not fail`() {
        assertNull(MusicXmlReader.read(""))
        assertNull(MusicXmlReader.read("<score-partwise><part>"))
        assertNull(MusicXmlReader.read("<score-partwise/>"))
        val odd = "<attributes><divisions>0</divisions><time><beats>x</beats><beat-type>0</beat-type></time><key><fifths>99</fifths></key></attributes>" +
            "<note><pitch><step>H</step><octave>44</octave></pitch><duration>-3</duration></note><note><duration>999999999999</duration></note>"
        MusicXmlReader.read(scoreOf(odd))?.let(MusicXmlToAbc::write)
    }

    @Test
    fun `a score of many parts one of which is very long is none`() {
        fun part(id: Int, measures: Int) = "<part id=\"P$id\">" + "<measure>${note("C")}</measure>".repeat(measures) + "</part>"
        fun scoreOf(parts: Int) = "<score-partwise><part-list/>${part(id = 0, measures = 1_000)}${(1 until parts).joinToString("") { part(id = it, measures = 1) }}</score-partwise>"

        assertNull(MusicXmlReader.read(scoreOf(parts = 401)))
        assertEquals(40, read(scoreOf(parts = 40)).parts.size)
    }

    @Test
    fun `a score by measures of too many parts is none`() {
        val parts = (1..400).joinToString("") { "<part id=\"P$it\">${note("C")}</part>" }

        assertNull(MusicXmlReader.read("<score-timewise><part-list/><measure>$parts</measure>${"<measure/>".repeat(1_000)}</score-timewise>"))
    }

    private fun abcOf(score: MusicXmlScore) = assertNotNull(MusicXmlToAbc.write(score)).abc

    private fun read(xml: String) = assertNotNull(MusicXmlReader.read(xml))

    private fun measureOf(content: String) = read(scoreOf(content)).parts.single().measures.single()

    private fun scoreOf(content: String) = "<score-partwise>$PARTS<part id=\"P1\"><measure number=\"1\">$content</measure></part></score-partwise>"

    private fun note(step: String, more: String = "", voice: String = "1") =
        "<note>$more<pitch><step>$step</step><octave>4</octave></pitch><duration>1</duration><voice>$voice</voice><type>quarter</type></note>"

    private companion object {
        const val DIVISIONS = "<attributes><divisions>1</divisions></attributes>"
        const val PARTS = "<part-list><score-part id=\"P1\"><part-name>Flute</part-name></score-part></part-list>"
    }
}
