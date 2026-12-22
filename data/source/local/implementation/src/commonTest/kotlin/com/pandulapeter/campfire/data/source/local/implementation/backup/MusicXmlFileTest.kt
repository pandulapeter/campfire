/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.attributes
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.harmony
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.lyric
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.note
import com.pandulapeter.campfire.data.source.local.implementation.backup.MusicXmlScores.score
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MusicXmlFileTest {

    @Test
    fun `a lead sheet is its verses with their chords over the whole score`() {
        val file = MusicXmlFile.read(MusicXmlScores.LEAD_SHEET, fallbackTitle = "score")!!

        assertEquals("Lantern Song.cho", file.name)
        assertEquals(
            """
            {title: Lantern Song}
            {artist: Anna Bell}
            {lyricist: Tom Gray}
            {key: G}
            {tempo: 96}
            {time: 4/4}
            {start_of_verse}
            [G]Lantern light [D7]burns [Em]low
            {end_of_verse}

            {start_of_verse}
            [G]Evening falls [D7]down [Em]slow
            {end_of_verse}

            {start_of_abc}
            X:1
            T:Lantern Song
            C:Anna Bell
            M:4/4
            L:1/8
            Q:1/4=96
            V:1 clef=treble
            K:G
            [V:1] "G"G4 A2 B2| "D7"F4 "Em"G4 |]
            w: 1.~Lan- tern light burns low
            w: 2.~Eve- ning falls down slow
            {end_of_abc}
            """.trimIndent(),
            file.bytes.decodeToString().trim(),
        )
    }

    @Test
    fun `a score with nothing sung gets a chord grid`() {
        val song = songOf(score(listOf(attributes() + harmony("C") + note("C5", 16), harmony("G", "dominant") + note("B4", 16))))

        assertTrue("{start_of_grid" in song)
        assertFalse("{start_of_verse}" in song)
        assertTrue("{start_of_abc}" in song)
    }

    @Test
    fun `a choir’s verse is its top part’s with the chords of whichever part has them`() {
        val song = songOf(
            score(
                listOf(attributes() + note("E5", 8, lyric("Low")) + note("D5", 8, lyric("moon"))),
                listOf(attributes() + harmony("C") + note("C4", 8, lyric("Hum")) + harmony("G") + note("B3", 8, lyric("hum"))),
            ),
        )

        assertTrue("{start_of_verse}\n[C]Low [G]moon\n{end_of_verse}" in song, song)
    }

    @Test
    fun `a chord between two syllables stands before the later one and one after the last ends the line`() {
        val song = songOf(
            score(
                listOf(
                    attributes() + note("C5", 4, lyric("ri", syllabic = "begin")) + harmony("F") + note("D5", 4) + note("E5", 4, lyric("ver", syllabic = "end")) +
                        harmony("G") + note("r", 4),
                ),
            ),
        )

        assertTrue("\nri[F]ver [G]\n" in song, song)
    }

    @Test
    fun `lyrics without chords are plain verses and brackets in them stay text`() {
        val song = songOf(score(listOf(attributes() + note("C5", 8, lyric("[ooh]")) + note("D5", 8, lyric("{aah}")))))

        val verse = song.substringAfter("{start_of_verse}\n").substringBefore("\n{end_of_verse}")
        assertFalse(verse.startsWith("[ooh]"), verse)
        assertFalse('{' in verse, verse)
    }

    @Test
    fun `a sum of beats is written as its total`() {
        val song = songOf(score(listOf(attributes(time = "3+2/8") + note("C5", 10, lyric("la")))))

        assertTrue("{time: 5/8}" in song, song)
        assertTrue("M:3+2/8" in song, song)
    }

    @Test
    fun `the tempo counts the beats of the meter and the tune keeps the score’s own`() {
        fun songOf(meter: String, beat: String, perMinute: String) = songOf(
            score(
                listOf(
                    attributes(time = meter) + "<direction><direction-type><metronome>$beat<per-minute>$perMinute</per-minute></metronome></direction-type></direction>" +
                        note("C5", 8, lyric("la")),
                ),
            ),
        )

        val compound = songOf("6/8", "<beat-unit>quarter</beat-unit><beat-unit-dot/>", "60")
        assertTrue("{tempo: 180}" in compound, compound)
        assertTrue("Q:3/8=60" in compound, compound)
        assertTrue("{tempo: 60}" in songOf("2/2", "<beat-unit>quarter</beat-unit>", "120"))
        assertTrue("{tempo: 120}" in songOf("4/4", "<beat-unit>half</beat-unit>", "60"))
        assertTrue("{tempo: 97.5}" in songOf("4/4", "<beat-unit>quarter</beat-unit>", "97.5"))
    }

    @Test
    fun `a score with no title is named and titled by its file`() {
        val file = MusicXmlFile.read(score(listOf(attributes() + note("C5", 16, lyric("la"))), title = null), fallbackTitle = "evening waltz")!!

        assertEquals("evening waltz.cho", file.name)
        assertTrue(file.bytes.decodeToString().startsWith("{title: evening waltz}"))
    }

    @Test
    fun `what is no whole score is not read`() {
        assertNull(MusicXmlFile.read(MusicXmlScores.LEAD_SHEET.dropLast(200), fallbackTitle = "cut"))
        assertNull(MusicXmlFile.read("", fallbackTitle = "empty"))
    }

    @Test
    fun `a sung score too long to draw keeps its verses without the tune and one not sung is not read`() {
        fun tooLong(more: String) = score(listOf(attributes() + note("C5", 16, more)) + List(25_000) { "" })

        val sung = MusicXmlFile.read(tooLong(lyric("la")), fallbackTitle = "score")!!
        val song = sung.bytes.decodeToString()
        assertTrue("{start_of_verse}\nla\n{end_of_verse}" in song, song)
        assertFalse("{start_of_abc}" in song)
        assertEquals(1, sung.leftOutPartCount)
        assertNull(MusicXmlFile.read(tooLong(""), fallbackTitle = "score"))
    }

    @Test
    fun `a score of too many parts says how many were left out`() {
        fun scoreOf(parts: Int) = score(*Array(parts) { listOf(attributes() + note("C5", 16)) }, names = List(parts) { "Part $it" })

        assertEquals(8, MusicXmlFile.read(scoreOf(40), fallbackTitle = "score")!!.leftOutPartCount)
        assertEquals(0, MusicXmlFile.read(scoreOf(2), fallbackTitle = "score")!!.leftOutPartCount)
    }

    private fun songOf(xml: String) = MusicXmlFile.read(xml, fallbackTitle = "score")!!.bytes.decodeToString()
}
