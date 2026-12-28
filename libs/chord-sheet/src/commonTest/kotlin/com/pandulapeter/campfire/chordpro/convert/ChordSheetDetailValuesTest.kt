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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordSheetDetailValuesTest {

    private fun headerOf(line: String, details: Set<Int> = emptySet()) = ChordSheetConverter.convert(detailLines = details, sheet = ChordSheet.ofPlainText("$line\n\nG      C\nLanterns on the hill\nD      G\nSwing along the shore")).single().substringBefore("\n\n")

    @Test
    fun `a key is read with its mode in words and without a remark`() {
        mapOf(
            "G minor" to "Gm", "Eb Major" to "Eb", "A-Moll" to "Am", "si bémol majeur" to "Bb", "fa dièse mineur" to "F#m", "sol maggiore" to "G",
            "Am (minor)" to "Am", "Db (com forma de C)" to "C", "Ab (in the shape of G)" to "G", "G, Em" to "G",
            "Cm (دو مینور)" to "Cm", "F# (fa dièse majeur)" to "F#", "Eb (Eb)" to "Eb",
        ).forEach { (value, key) -> assertEquals(key, ChordSheetDetailValues.key(value), value) }
        listOf("here we go", "a", "C to D", "", "Cm (C)", "G (Em)", "D (G shapes)").forEach { assertNull(ChordSheetDetailValues.key(it), it) }
        // A remark of any other kind is the player's to read.
        assertEquals("{key: E (capo 2, sounds in F#)}", headerOf("Key: E (capo 2, sounds in F#)"))
        assertEquals("{key: Gm}", headerOf("Original key: G minor"))
        assertEquals("{key: Gm}", headerOf("Tonart: G-Moll"))
    }

    @Test
    fun `a capo switched off is a capo of none the file says`() {
        for (line in listOf("Capo OFF", "Capo: off")) assertEquals("{capo: 0}", headerOf(line), line)
        for (line in listOf("Capo offered", "Off with the capo")) assertFalse("{capo" in headerOf(line), line)
    }

    @Test
    fun `a tempo is a whole number a metronome counts`() {
        assertEquals("{tempo: 97}", headerOf("Tempo: 96.5 bpm"))
        assertEquals("{tempo: 97}", headerOf("96.5bpm"))
        assertEquals("{tempo: 72}", headerOf("Slowly Q=72"))
        assertEquals("{tempo: 130}", headerOf("= 130"))
        assertFalse("{time" in headerOf("1/4"))
        assertFalse("{album" in headerOf("Album: fara album"))
        for (line in listOf("BPM: 0", "=20", "Em =20")) assertFalse("{tempo" in headerOf(line), line)
    }

    @Test
    fun `a time signature is read alone and before a remark`() {
        assertEquals("{time: 6/8}", headerOf("6/8", setOf(0)))
        // In a document it may as well count the page.
        assertFalse("{time" in headerOf("6/8"))
        assertEquals("{time: 6/8}", headerOf("Rhythm: 6/8 (slow)"))
        assertFalse("{time" in headerOf("3/11"))
    }

    @Test
    fun `a capo in other words is read by the one number after its name`() {
        listOf("Capo kell a 3. bundra!", "Capodastre en case 3", "Standard tuning, capo on 3rd", "(Capo 3)", "----CAPO 3----", "Put the capo on the 3rd fret", "Capo +3", "kapodaster na III progu", "Capodastru pe III sau transpuneți").forEach {
            assertEquals("{capo: 3}", headerOf(it), it)
        }
        listOf("Put your capo on fret 3 or 5", "play it without capo 3", "transpose -1 or a capo", "Use a capo for the C9 shape", "Da capo 2x", "I play this with a capo", "(CAPO ON 3RD FRET) (NO CAPO)").forEach { assertFalse("{capo" in headerOf(it), it) }
    }

    @Test
    fun `a row of a site’s details gives the ones with a value’s shape`() {
        assertEquals("{capo: 3}\n{tempo: 106}\n{time: 3/4}", headerOf("Niveau facile · 8 accords sans barré · la mineur · capo 3 · 106 bpm, 3/4", setOf(0)).lines().sortedBy { listOf("key", "capo", "tempo", "time").indexOfFirst { name -> name in it } }.joinToString("\n"))
        val database = headerOf("The Invented Band, Riverlight, 1984, 4/4, Mineur, Mi, 83bpm", setOf(0))
        assertTrue("{time: 4/4}" in database && "{tempo: 83}" in database && "{key" !in database, database)
        // A title among them is lost with the line unless the line is known to be no title.
        assertEquals("{title: Riverlight, Key: G, 3/4}", headerOf("Riverlight, Key: G, 3/4"))
        assertEquals("{key: A}\n{tempo: 70}", headerOf("Key: A · Tempo: 70bpm · Simplify", setOf(0)))
        assertEquals("{key: F#m}\n{tempo: 70}", headerOf("Key: F# minor · Tempo: 70bpm", setOf(0)))
        assertEquals("{capo: 3}\n{tempo: 70}", headerOf("Key: Original · Capo: 3 · Tempo: 70bpm", setOf(0)).substringBefore("\n\n"))
        // Two bare notes are a list of chords.
        assertNull(ChordSheetDetailValues.summary("G, Em", isDetail = true))
        assertNull(ChordSheetDetailValues.summary("Lanterns, 4/4", isDetail = true))
    }

    @Test
    fun `a composer keeps an arranger and loses only a sentence of the site`() {
        assertEquals("{composer: Trad. arr. Dana Levi}", headerOf("Composer: Trad. arr. Dana Levi"))
        assertEquals("{composer: Dana Levi feat. Sam Ray}", headerOf("Composer: Dana Levi feat. Sam Ray"))
        assertEquals("{composer: Dana Levi}", headerOf("Composer: Dana Levi. Sent by a visitor who found a mistake"))
    }

    @Test
    fun `a line of very many labels is no row of credits`() {
        assertTrue("{lyricist" !in headerOf("Composer: a ".repeat(30_000)))
    }

    @Test
    fun `a song nobody known wrote has no artist for that`() =
        assertEquals("{composer: lidová}\n{lyricist: lidová}", headerOf("Autor hudby a textu: lidová"))

    @Test
    fun `two credits on one line are read apart and a site’s sentence behind one is left out`() {
        assertEquals("{lyricist: דנה לוי}\n{composer: סם ריי}", headerOf("מילים: דנה לוי לחן: סם ריי"))
        assertEquals("{lyricist: Dana Levi}\n{composer: Sam Ray}", headerOf("Lyrics by: Dana Levi, Music by: Sam Ray"))
        assertEquals("{composer: J. H. Ray}", headerOf("Composer: J. H. Ray. Something wrong? Tell us."))
    }

    @Test
    fun `a long list of names is who wrote the song and a paragraph run onto them is not`() {
        val names = List(8) { "Dana Levi$it" }.joinToString(", ")
        assertEquals("{artist: $names}", headerOf("Written by: $names"))
        val prose = "Dana Levi did you know: the song was written on a hill over the harbour, and played there for the first time"
        assertFalse("{artist" in headerOf("Written by: $prose"))
    }

    @Test
    fun `an artist or a time signature named twice is written once`() {
        assertEquals("{artist: The Millers}", headerOf("Artist: The Millers\nArtiste: Millers, The"))
        assertEquals("{artist: Dana Levi}", headerOf("Singer:- Dana Levi"))
        assertEquals("{artist: Dana Levi (arr.: Sam Ray)}", headerOf("Paroles & musique: Dana Levi (arr.: Sam Ray)"))
        assertEquals("{capo: 2}", headerOf("Capo: 2Autor: juan52 [pro]Dificultad: media"))
        assertEquals("{time: 6/8}", headerOf("Time: 6/8\nRhythm: 6/8 slow"))
    }

    @Test
    fun `the writers of a song are its artist only where nobody else is named`() {
        assertEquals("{artist: Dana Levi}", headerOf("Words and music: Dana Levi"))
        assertEquals("{artist: Dana Levi}", headerOf("Artist: Dana Levi\nWords and music: Dana Levi"))
        assertEquals("{artist: The Invented Band}\n{composer: Dana Levi}\n{lyricist: Dana Levi}", headerOf("Artist: The Invented Band\nWords and music: Dana Levi"))
    }

    @Test
    fun `a singer’s cue or a sentence with a capo is sung under a row of a song that has begun`() {
        for (line in listOf("Singer: green river stone", "Singers: paper lantern hill", "Performer: silver button box", "capo green on river 3 stone")) {
            assertSung(line, "D     G\nwillow basket by the gate\nG    C\n$line")
            assertSung(line, "D     G\nwillow basket by the gate\n\nG  C\n$line\nG       D\nyellow window by the door")
        }
    }

    @Test
    fun `a detail right under a chord row stays one`() {
        val details = mapOf(
            "120 bpm" to "{tempo: 120}", "\u2669 = 120" to "{tempo: 120}", "= 120" to "{tempo: 120}", "Tempo: 92" to "{tempo: 92}",
            "Capo on the 2nd fret" to "{capo: 2}", "Capo: 3" to "{capo: 3}", "Capo 3" to "{capo: 3}", "Put the capo on fret 3" to "{capo: 3}",
            "Artist: The Invented Band" to "{artist: The Invented Band}", "Album: Paper Lanterns" to "{album: Paper Lanterns}",
            "Words and music by Dana Levi" to "{artist: Dana Levi}", "Writer: Dana Levi" to "{artist: Dana Levi}",
        )
        for (row in listOf("G C D G", "G    C")) for ((line, header) in details) songOf("$row\n$line\n\nG       D\nyellow window by the door").let { assertTrue(header in it, "$row\n$line\n$it") }
    }

    @Test
    fun `a singer named under an intro or a list of chords is a detail`() {
        for (row in listOf("G C D G", "G  C  D  G", "G   C   D   G", "G        C        D        G        C")) {
            val song = songOf("$row\nSinger: Dana Levi\n\nG       D\nyellow window by the door")
            assertTrue("{artist: Dana Levi}" in song, "$row\n$song")
        }
        for (row in listOf("G C D Em", "Am   C    G#m  E", "G      C")) {
            val song = songOf("$row\nSinger: Dana Levi\nG       D\nyellow window by the door")
            assertTrue("{artist: Dana Levi}" in song, "$row\n$song")
        }
    }

    private fun assertSung(line: String, sheet: String) = songOf(sheet).let { song -> assertTrue(line in song.replace(Regex("\\[[^\\]]*]"), "") && "{artist" !in song && "{capo" !in song, song) }

    private fun songOf(sheet: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText("Green River Stone\n\n$sheet")).single()
}
