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

class ChordSheetDetailLinesTest {

    private fun convert(text: String, vararg details: Int) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), detailLines = details.toSet()).single().trim()

    @Test
    fun `a label and the value on the line after it are read as one detail`() {
        val song = "Key\n\nEb Major\nTime signature\n4/4\n\nEb     Ab\nLanterns on the hill"
        assertEquals("{key: Eb}\n{time: 4/4}\n\n[Eb]Lantern[Ab]s on the hill", convert(song, 0, 2, 3, 4))
    }

    @Test
    fun `what stands under a label is its value only by its shape`() {
        val song = "Time\nThe Invented Band\nKey\nCapo 3\n\nG      C\nLanterns on the hill"
        assertEquals("{capo: 3}\n\n{comment: The Invented Band}\n\n[G]Lantern[C]s on the hill", convert(song, 0, 1, 2, 3))
    }

    @Test
    fun `a detail nothing reads is a comment and the same line unmarked stays`() {
        val song = "Riverlight\n\nFrom the album Shorelines\n\nG      C\nLanterns on the hill\n\nAdded by a visitor"
        assertEquals("{title: Riverlight}\n\n{comment: From the album Shorelines}\n\n[G]Lantern[C]s on the hill\n\n{comment: Added by a visitor}", convert(song, 2, 7))
        assertEquals("{title: Riverlight}\n\nFrom the album Shorelines\n\n[G]Lantern[C]s on the hill\n\nAdded by a visitor", convert(song))
    }

    @Test
    fun `a value on the line under a row of glued details is the last one’s`() =
        assertEquals("{key: Am}\n{capo: 2}\n\n[G]Lantern[C]s on the hill", convert("Tuning: E A D G B EKey: AmCapo: \n2nd fret\n\nG      C\nLanterns on the hill", 0, 1))

    @Test
    fun `a tuning in the page’s own words is read and the standard one goes`() {
        val song = "Riverlight\n\n%s\n\nG      C\nLanterns on the hill"
        assertEquals(true, "{meta: tuning E-A-D-G-B-D}" in convert(song.replace("%s", "Accordage E-A-D-G-B-D"), 2))
        for (line in listOf("Standard Tuning", "Accordage E-A-D-G-B-E", "Capo", "72.5")) {
            assertEquals("{title: Riverlight}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 2), line)
        }
    }

    @Test
    fun `an ordinary word labels a credit an album or a year only among the details`() {
        val song = "%s\n\nG      C\nLanterns on the hill"
        mapOf(
            "Text: Dana Levi" to "{lyricist: Dana Levi}",
            "Music: Sam Ray" to "{composer: Sam Ray}",
            "Autor\tDana Levi" to "{artist: Dana Levi}",
            "Paroles de Dana Levi" to "{lyricist: Dana Levi}",
            "Anno d'uscita: 1985" to "{year: 1985}",
            "(kapodaster na III progu)" to "{capo: 3}",
            "(1978)" to "{year: 1978}",
            "Original key Em" to "{key: Em}",
            "گام لا مینور" to "{key: Am}",
            "The Millers, An Album, 1984, 4/4, 83bpm" to "{time: 4/4}\n{tempo: 83}\n\n{comment: The Millers, An Album, 1984}",
        ).forEach { (line, expected) -> assertEquals("$expected\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 0), line) }
        assertEquals("{title: Text: Dana Levi}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", "Text: Dana Levi")))
    }

    @Test
    fun `an ordinary label over no name is a comment`() {
        val song = "%s\n\nG      C\nLanterns on the hill"
        for (line in listOf("Words: 245", "Music: slow rock", "I play this in standard tuning with a capo")) {
            assertEquals("{comment: $line}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 0), line)
        }
        assertEquals("[G]Lantern[C]s on the hill", convert(song.replace("%s", "(by  )"), 0).substringAfter("}\n\n"))
    }

    @Test
    fun `a detail naming the song once more is no comment`() {
        val song = "Riverlight\nThe Invented Band\nKey: G\n\nG      C\nLanterns on the hill\n\n"
        for (line in listOf("The Invented Band", "Riverlight Chords", "The Invented Band - Riverlight")) assertEquals(convert(song, 2), convert(song + line, 2, 7), line)
    }

    @Test
    fun `a detail before the headings of a lyrics page is a comment under its header`() {
        val song = "Riverlight\n\nFrom a tour\n\n[Verse 1]\nLanterns on the hill\nSwing along the shore"
        val converted = convert(song, 2)
        assertTrue(converted.indexOf("{comment: From a tour}") in 0 until converted.indexOf("Lanterns"), converted)
    }

    @Test
    fun `a chorus named last is a recall though the credits stand under it`() {
        val converted = convert("[Chorus]\nLanterns on the hill\nSwing along the shore\n\n[Verse 1]\nGo out with the tide\nGo in with the moon\n\n[Chorus]\n\nMusic: Dana Levi", 10)
        assertTrue(converted.endsWith("{chorus}"), converted)
    }

    @Test
    fun `what a site says of itself among the details is no comment`() {
        val song = "%s\n\nG      C\nLanterns on the hill"
        for (line in listOf("כיוון: E A D G B E", "Bpm: 0", "Niveau intermédiaire, 4 accords dont 1 barré")) assertEquals("[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 0), line)
        assertEquals("{key: Am}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", "כיוון: E A D G B E • סולם: Am"), 0))
        assertEquals("{artist: Dana Levi}\n\n{comment: Tematica: Diverse}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", "Autor: Dana Levi | Album: fara album | Tematica: Diverse"), 0))
    }

    @Test
    fun `two sentences crediting one name each are not a label and its value`() {
        val song = "Paroles de Dana Levi\nMusique de Sam Ray\n\nG      C\nLanterns on the hill"
        assertEquals("{lyricist: Dana Levi}\n{composer: Sam Ray}\n\n[G]Lantern[C]s on the hill", convert(song, 0, 1))
    }

    @Test
    fun `who wrote a song they perform is its writer too`() {
        val song = "Artist: Dana Levi\nWritten by: DANA LEVI\n\nG      C\nLanterns on the hill"
        assertEquals("{artist: Dana Levi}\n{composer: DANA LEVI}\n{lyricist: DANA LEVI}\n\n[G]Lantern[C]s on the hill", ChordSheetConverter.convert(sheet = ChordSheet.ofPlainText(song), detailLines = setOf(0, 1), knownArtist = "Dana Levi").single().trim())
        assertEquals("{artist: Dana Levi}\n\n[G]Lantern[C]s on the hill", convert(song, 0, 1))
    }

    @Test
    fun `a capo line no value is read from is a comment`() =
        assertEquals("{comment: Kapodaster na progu}\n\n[G]Lantern[C]s on the hill", convert("Kapodaster na progu\n\nG      C\nLanterns on the hill", 0))

    @Test
    fun `a second tempo among the details is no change`() {
        val song = "Tempo: 90\n\nG      C\nLanterns on the hill\n\nTempo: 120"
        assertEquals("{tempo: 90}\n\n[G]Lantern[C]s on the hill", convert(song, 0, 5))
    }

    @Test
    fun `a chord’s shape among the details still defines the chord`() {
        assertEquals("{define: Em7 base-fret 1 frets 0 2 2 0 3 3}", convert("Em7: 022033\n\nEm7    C\nLanterns on the hill", 0).lines().first())
    }

    @Test
    fun `a chord row a heading and a line under a chord row stay though marked`() {
        val song = "Lanterns on the hill\n\nChorus\nG      C\nSwing along the shore\n\nAm F"
        assertEquals(convert(song), convert(song, 2, 3, 4, 6))
    }

    @Test
    fun `a detail after the song is read and a lyrics-only page takes its details too`() {
        val verses = List(16) { "Lanterns on the hill" }.joinToString("\n")
        assertEquals("{key: Em}\n\n$verses", convert("$verses\n\nKey: E minor", 17))
        assertEquals("$verses\n\nKey: E minor", convert("$verses\n\nKey: E minor"))
    }

    @Test
    fun `a sentence crediting the recording names the artist where no label does`() {
        val song = "As recorded by The Invented Band\n\nG      C\nLanterns on the hill"
        assertEquals("{artist: The Invented Band}\n\n[G]Lantern[C]s on the hill", convert(song, 0))
        assertEquals("{artist: Dana Levi}\n\n[G]Lantern[C]s on the hill", convert(song.replace("As recorded by The Invented Band", "(Letra y música de Dana Levi)"), 0))
        assertEquals("{comment: By the light of the moon}\n\n[G]Lantern[C]s on the hill", convert(song.replace("As recorded by The Invented Band", "By the light of the moon"), 0))
        val both = convert("Riverlight\n\nWritten by Dana Levi\n$song", 2, 3)
        assertEquals("{title: Riverlight}\n{composer: Dana Levi}\n{lyricist: Dana Levi}\n{artist: The Invented Band}\n\n[G]Lantern[C]s on the hill", both)
        assertEquals("{artist: Dana Levi}\n\n{comment: As recorded by The Invented Band}\n\n[G]Lantern[C]s on the hill", convert("Artist: Dana Levi\n$song", 0, 1))
    }
}
