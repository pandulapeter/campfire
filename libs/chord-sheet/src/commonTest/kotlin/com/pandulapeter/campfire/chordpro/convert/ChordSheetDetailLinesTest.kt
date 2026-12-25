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
    fun `a key on a line of its own among the details is the song’s and never its first chord`() {
        val song = "D\nminor\n90\nBPM\n\nDm     C\nLanterns on the hill"
        assertEquals("{key: Dm}\n\n[Dm]Lantern[C]s on the hill", convert(song, 0, 1, 2, 3))
        assertEquals("{key: Dm}\n{capo: 2}\n\n[Dm]Lantern[C]s on the hill", convert(song.replace("90\nBPM", "Capo: 2"), 0, 1, 2))
        assertEquals("{key: G}\n\n{comment: G mixolydian}\n\n[Dm]Lantern[C]s on the hill", convert(song.replace("D\nminor", "G\nmixolydian"), 0, 1, 2, 3))
        assertEquals("{key: Em}\n\n[G]Lantern[C]s on the hill", convert("Key\nE\nminor\n\nG      C\nLanterns on the hill", 0, 1, 2))
    }

    @Test
    fun `a cue to the band or the singer beside a detail names no artist`() {
        val verses = List(8) { "G      C\nLanterns on the hill" }.joinToString("\n")
        assertTrue("{artist" !in convert("$verses\n\nBand: G C D G\nTempo: 90", 18))
        assertTrue("{artist" !in convert("$verses\nSinger: Go out with the tide\n$verses\n\nSinger: Amen\nTempo: 90", 35))
    }

    @Test
    fun `a credit or a labelled value right against a detail is one too`() {
        val verses = List(8) { "G      C\nLanterns on the hill" }.joinToString("\n")
        val credited = convert("$verses\n\nComposer: Sam Ray\nSung by Dana Levi.\nSinger: Dana Levi\nTempo: 90", 17, 20)
        assertTrue(credited.startsWith("{artist: Dana Levi}\n{composer: Sam Ray}\n{tempo: 90}\n\n[G]Lantern"), credited)
        assertTrue(credited.endsWith("[G]Lantern[C]s on the hill"), credited)
        // The song's own header wins, and the line that says otherwise stays as a comment.
        val named = convert("Riverlight\nArtist: The Invented Band\n\n$verses\n\nSung by Dana Levi\nTempo: 90", 21)
        assertTrue("{artist: The Invented Band}" in named && "{comment: Sung by Dana Levi}" in named, named)
    }

    @Test
    fun `a line against a detail with no value of its label or a sentence of its own stays`() {
        val verses = List(8) { "G      C\nLanterns on the hill" }.joinToString("\n")
        for (line in listOf("Tono: Original", "Sung by the river", "By the river")) {
            val converted = convert("$verses\n\n$line\nTempo: 90", 18)
            assertTrue("\n$line" in converted && "{artist" !in converted && "{key" !in converted, converted)
        }
        // Another line's words may say there is none.
        val converted = convert("$verses\n\nCapo ei tarvita\nTempo: 90\nCapo: 3", 17, 18)
        assertTrue("{capo" !in converted, converted)
        assertTrue("{capo: 3}" in convert("$verses\n\nTempo: 90\nCapo: 3", 17))
    }

    @Test
    fun `a time signature a tempo and a capo said among other words are the song’s and the words a comment`() {
        val song = "%s\n\nG      C\nLanterns on the hill"
        mapOf(
            "Polka, 2/4" to "{time: 2/4}",
            "Timing 6/8" to "{time: 6/8}",
            "Waltz in 3/4" to "{time: 3/4}",
            "Style: 4/4 Tempo 102" to "{tempo: 102}\n{time: 4/4}",
            "The song is played capoed at the 7th fret." to "{capo: 7}",
            "2nd EDIT! : Capo 2....forgot to mention that!" to "{capo: 2}",
        ).forEach { (line, expected) -> assertEquals("$expected\n\n{comment: $line}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 0), line) }
        // What the song's own header says stands.
        assertTrue("{capo: 3}" in convert("Capo: 3\nEasier with the capo at the 5th fret of the guitar\n\nG      C\nLanterns on the hill", 0, 1))
    }

    @Test
    fun `numbers that may count something else fill nothing`() {
        val song = "%s\n\nG      C\nLanterns on the hill"
        for (line in listOf("Mostly in 3/4, here and there in 4/4", "Added on 12/4/2019", "Page 2/4", "Updated 3/4", "Play it with a capo on the 2nd or 4th fret here", "I use a capo for the F#2 shape of the bridge there", "There is no need of a capo on the 3rd fret here", "A capo and then you may as well play 5 of them")) {
            assertEquals("{comment: $line}\n\n[G]Lantern[C]s on the hill", convert(song.replace("%s", line), 0), line)
        }
    }

    @Test
    fun `a chord among the details that a line is sung under or that is one of several is no key`() {
        val song = "4/4\nG\nSwing along\n\nG      C\nLanterns on the hill"
        assertTrue("{key" !in convert(song, 0, 1), convert(song, 0, 1))
        assertTrue("{key" !in convert(song.replace("Swing along", "C"), 0, 1, 2))
        // The chord a song ends on stands among what the page says after it.
        assertTrue("{key" !in convert("G      C\nLanterns on the hill\n\nG\nAdded by a visitor", 3, 4))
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
