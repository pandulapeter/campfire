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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnSongFileTest {

    private fun read(text: String, fallbackTitle: String = "riverlight") = OnSongFile.read(text, fallbackTitle)

    private fun count(text: String, of: String) = text.windowed(of.length).count { it == of }

    @Test
    fun `a bare title and artist over chords and lyrics come out as ChordPro`() {
        val text = read("Riverlight\nThe Invented Band\n\n$SHEET")

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("Riverlight", metadata.title)
        assertEquals("The Invented Band", metadata.artist)
        assertTrue("[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `a labelled header is read`() {
        val text = read("Title: Riverlight\nArtist: The Invented Band\nKey: G\nCapo: 2\nKeywords: Folk, Water\n\n$SHEET")

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("Riverlight", metadata.title)
        assertEquals("The Invented Band", metadata.artist)
        assertEquals(2, metadata.capo)
        assertEquals(listOf("Folk", "Water"), metadata.tags)
    }

    @Test
    fun `a key in brackets is read as the key it names`() {
        val text = read("Riverlight\nKey: [A]\nCapo: 2\n\n[A]Down by the [E]river")

        assertEquals("G", ChordProParser.parseMetadata(text).key, text)
    }

    @Test
    fun `a label with nothing after it leaves its value to the library`() {
        val text = OnSongFile.read("Riverlight\nKey:\nTempo:\n\n$SHEET", "x", details(title = "Riverlight", key = "G")).text

        assertEquals("G", ChordProParser.parseMetadata(text).key, text)
        assertFalse("Tempo" in text, text)
    }

    @Test
    fun `a label of more words or of the player’s own does not end the header`() {
        val text = read("Riverlight\nThe Invented Band\nOriginal Key: [A]\nKey: [G]\nNotes: Not too fast\nTempo: 90\n\nVerse 1:\n$SHEET")

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals(listOf("The Invented Band", "G", "90"), listOf(metadata.artist, metadata.key, metadata.tempo))
        assertTrue("{comment: Notes: Not too fast}" in text && "Original" !in text, text)
    }

    @Test
    fun `a section written on the last lines of the header is the song’s and moves with its capo`() {
        val text = read("Riverlight\nKey: G\nCapo: 2\nMood: calm\nIntro: G D Em C\nTempo: 90\nOutro: G\n\n[G]Down by the [D]river")

        assertTrue("{comment: Intro}\n[F] [C] [Dm] [Bb]" in text, text)
        assertTrue("{comment: Outro}\n[F]" in text, text)
        assertTrue("{comment: Mood: calm}" in text && "{tempo: 90}" in text, text)
        assertTrue("\nChorus: Oh happy day\n" in read("Riverlight\nKey: G\nChorus: Oh happy day\n\n[G]Down by the [D]river"))
    }

    @Test
    fun `words with a colon right under the labels are the song’s`() {
        val text = read("Riverlight\nKey: G\nAnd then she said: come down\n$SHEET")

        assertTrue("\nAnd then she said: come down\n[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `a bracketed key in a directive is read as the key it names`() =
        assertEquals("D", ChordProParser.parseMetadata(read("{title: Riverlight}\n{key: [D]}\n\n$SHEET")).key)

    @Test
    fun `a set exported into one file is each of its songs`() {
        val songs = ChordProSplitter.split(
            read("Riverlight\nThe Invented Band\nKey: G\n\n$SHEET\n\n---\nWeir Song\nNobody\nKey: D\nTempo: 90\n\n$SHEET\n\n---\nIntermission\n\n---\n\nLast Boat\n\n$SHEET"),
        ).map { ChordProParser.parseMetadata(it) }

        assertEquals(listOf("Riverlight", "Weir Song", "Intermission", "Last Boat"), songs.map { it.title })
        assertEquals(listOf("The Invented Band", "Nobody", null, null), songs.map { it.artist })
        assertEquals(listOf("G", "D", null, null), songs.map { it.key })
    }

    @Test
    fun `a line of dashes inside a song of a set does not part that song`() {
        val songs = ChordProSplitter.split(
            read("Riverlight\nKey: G\n\n$SHEET\n\n---\n\nChorus:\n$SHEET\n\n---\n[C]Carry me\n\n---\n$SHEET\n\n---\nWeir Song\nNobody\nKey: D\n\n$SHEET\n\n---\nLast Boat\n\n$SHEET"),
        )

        assertEquals(listOf("Riverlight", "Weir Song", "Last Boat"), songs.map { ChordProParser.parseMetadata(it).title })
        assertTrue("[C]Carry me" in songs.first() && "{start_of_chorus: Chorus}" in songs.first(), songs.first())
    }

    @Test
    fun `a line of dashes inside a song does not part it`() {
        val text = read("Riverlight\nKey: G\n\n$SHEET\n\n---\nChorus:\n$SHEET\n\n---\nKey: A\n$SHEET")

        assertEquals(1, ChordProSplitter.split(text).size, text)
    }

    @Test
    fun `a header the body declares is not written twice`() {
        val text = read("Riverlight\n\n{title: Riverlight}\n$SHEET")

        assertEquals(1, count(text, "{title:"), text)
    }

    @Test
    fun `a file whose first line is a chord row keeps the fallback title`() {
        val text = read(SHEET)

        assertEquals("riverlight", ChordProParser.parseMetadata(text).title)
        assertTrue("[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `a song titled with a chord name keeps its title`() {
        val text = read("Am\nThe Invented Band\n\n$SHEET", fallbackTitle = "Am")

        assertEquals("Am", ChordProParser.parseMetadata(text).title)
        assertEquals("The Invented Band", ChordProParser.parseMetadata(text).artist)
    }

    @Test
    fun `a header without a blank line after it ends at its third bare line`() {
        val text = read("Riverlight\nThe Invented Band\n$SHEET")

        assertEquals("The Invented Band", ChordProParser.parseMetadata(text).artist)
        assertTrue("[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `chords are set on both sides of a directive in the body`() {
        val text = read("Riverlight\n\n$SHEET\n{c: Slowly}\n$SHEET")

        assertEquals(2, count(text, "[G]Down by the [D]river"), text)
        assertTrue("{c: Slowly}" in text, text)
    }

    @Test
    fun `a tab keeps its chord row and its columns as written`() {
        val tab = "    G         D\ne|--3---------2--|\n\nB|--0---------3--|"
        val text = read("Riverlight\n\n$SHEET\n\n{start_of_tab}\n$tab\n{end_of_tab}\n\n$SHEET")

        assertTrue("{start_of_tab}\n$tab\n{end_of_tab}" in text, text)
        assertEquals(2, count(text, "[G]Down by the [D]river"), text)
        assertTrue("river\n\n{start_of_tab}" in text, text)
    }

    @Test
    fun `a bracketed section heading is no chord so the chord rows under it are set`() {
        val text = read("Riverlight\nThe Invented Band\n\n[Chorus]\nG               D\nWalking down the road")

        assertTrue("[G]Walking down the [D]road" in text, text)
        assertFalse("[Chorus]" in text, text)
    }

    @Test
    fun `a chord set against a syllable is kept as written even where it reads as no chord name`() {
        val text = read("Riverlight\nThe Invented Band\n\n[G*]Down by the river")

        assertTrue("[G*]Down by the river" in text, text)
    }

    @Test
    fun `a body of lyrics only is escaped`() {
        val text = read("Riverlight\n\nDown by [the] river\n# not a comment")

        assertFalse("[the]" in text, text)
        assertFalse(text.lines().last().startsWith("#"), text)
    }

    @Test
    fun `line breaks written by Windows are read`() {
        val text = read("Riverlight\r\nThe Invented Band\r\n\r\n${SHEET.replace("\n", "\r\n")}")

        assertEquals("The Invented Band", ChordProParser.parseMetadata(text).artist)
        assertFalse('\r' in text, text)
    }

    @Test
    fun `the names of sections over inline chords open their sections`() {
        val text = read(
            "Riverlight\nThe Invented Band\n\nIntro:\n[G] [D]\n\nVerse 1:\n[G]Down by the [D]river\n\n[C]Over the [G]weir\n\n" +
                "Chorus:\n[Em]Roll on\n\nVerse 2:\n[G]Back to the [D]sea\n\nChorus:",
        )

        assertTrue("{comment: Intro}\n[G] [D]" in text, text)
        assertTrue("{start_of_verse: Verse 1}\n[G]Down by the [D]river\n\n[C]Over the [G]weir\n{end_of_verse}" in text, text)
        assertTrue("{start_of_chorus: Chorus}\n[Em]Roll on\n{end_of_chorus}" in text, text)
        assertTrue(text.trimEnd().endsWith("{comment: Chorus}"), text)
    }

    @Test
    fun `any words with a colon starting a paragraph name a section`() {
        val text = read("Riverlight\n\nBy the water:\nG  D\n\nAnd then she said:\n[G]Down by the river\nHe answered:\n[D]Yes")

        assertTrue("{comment: By the water}\n[G]" in text, text)
        assertTrue("{comment: And then she said}\n[G]Down by the river\nHe answered:\n[D]Yes" in text, text)
    }

    @Test
    fun `instructions to the app and marks of style are left out`() {
        val text = read(
            "Riverlight\n\nVerse 1:\nat: 7,1\nMIDI: 1.2\n*[G]Down by the [D]river\n/or slowly\n!&red:louder\n" +
                ">yellow:[C]softer <*and> [G]lower\n/ / / /",
        )

        assertTrue(
            "{start_of_verse: Verse 1}\n[G]Down by the [D]river\nor slowly\nlouder\n[C]softer and [G]lower\n/ / / /\n{end_of_verse}" in text,
            text,
        )
    }

    @Test
    fun `a song that is ChordPro throughout keeps its own header and sections`() {
        val song = "{title: Riverlight}\n{artist: The Invented Band}\n{key: G}\n\n{start_of_verse}\n[G]Down by the [D]river\n{end_of_verse}\n"

        assertEquals(song, read(song))
    }

    @Test
    fun `labels a song has no place for do not become lyrics`() {
        val text = read("Riverlight\nThe Invented Band\nKey: G\nTransposedKey: A\nBook: Blue\nPitch: A\nFooter: 2020 Nobody\n\n$SHEET")

        assertFalse("Blue" in text || "Pitch" in text || "Transposed" in text, text)
        assertEquals("2020 Nobody", ChordProParser.parseMetadata(text).copyright)
    }

    @Test
    fun `what the library says fills in only what the text leaves out`() {
        val details = details(title = "Riverlight", artist = "The Invented Band", key = "D", keywords = "Folk")

        val declared = ChordProParser.parseMetadata(OnSongFile.read("Weir Song\nNobody\nKey: G\n\n$SHEET", "x", details).text)
        assertEquals(listOf("Weir Song", "Nobody", "G"), listOf(declared.title, declared.artist, declared.key))

        val undeclared = OnSongFile.read("Down in the valley\nWhere nobody goes\n\n$SHEET", "x", details).text
        val metadata = ChordProParser.parseMetadata(undeclared)
        assertEquals(listOf("Riverlight", "The Invented Band", "D"), listOf(metadata.title, metadata.artist, metadata.key))
        assertEquals(listOf("Folk"), metadata.tags)
        assertTrue("Down in the valley\nWhere nobody goes" in undeclared, undeclared)
    }

    @Test
    fun `a library song whose text starts without its title keeps its first chords over their words`() {
        val details = details(title = "Riverlight", artist = "The Invented Band", key = "G", keywords = null)

        listOf(
            "Verse 1:\nG           D\nDown by the river",
            "Down in the valley\nG           D\nDown by the river",
            "G           D\nDown by the river",
        ).forEach { text ->
            val read = OnSongFile.read(text, "x", details).text
            assertTrue("[G]Down by the [D]river" in read, read)
        }
        val indented = OnSongFile.read("     G      D\nDown by the river", "x", details).text
        assertTrue("Down [G]by the [D]river" in indented, indented)
    }

    @Test
    fun `a chord row right under the title is no artist but where the library names it so`() {
        val text = "Riverlight\nG           D\nDown by the river"
        val read = OnSongFile.read(text, "x", details(title = "Riverlight", artist = "The Invented Band", key = "G", keywords = null)).text
        assertEquals("The Invented Band", ChordProParser.parseMetadata(read).artist)
        assertTrue("[G]Down by the [D]river" in read, read)
        assertTrue("[G]Down by the [D]river" in read(text))

        val named = OnSongFile.read("Riverlight\nAm\n\n$SHEET", "x", details(title = "Riverlight", artist = "Am", key = "G", keywords = null)).text
        assertEquals("Am", ChordProParser.parseMetadata(named).artist)
    }

    @Test
    fun `an artist whose name reads as chords keeps the header`() = listOf("D-A-D", "A").forEach { artist ->
        val metadata = ChordProParser.parseMetadata(read("Riverlight\n$artist\nKey: G\nCapo: 2\nTempo: 90\n\n$SHEET"))
        assertEquals(listOf(artist, "F", "2", "90"), listOf(metadata.artist, metadata.key, metadata.capo?.toString(), metadata.tempo))
        listOf("\n$SHEET", "Verse 1:\n$SHEET").forEach { body ->
            assertEquals(artist, ChordProParser.parseMetadata(read("Riverlight\n$artist\n$body")).artist)
        }
    }

    @Test
    fun `a capo keeps what the song sounds by moving its chords down to the shapes it raises`() {
        val text = read("Riverlight\nKey: A\nCapo: 2\n\n[A]Down by the [E7]river\n\nA          E\nDown by the river")

        val metadata = ChordProParser.parseMetadata(text)
        assertEquals("G" to 2, metadata.key to metadata.capo)
        assertTrue("[G]Down by the [D7]river" in text, text)
        assertTrue("[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `a capo the text declares as ChordPro is about the shapes already written`() {
        val text = read("{title: Riverlight}\n{key: G}\n{capo: 2}\n\n[G]Down by the [D]river")

        assertTrue("{key: G}\n{capo: 2}" in text && "[G]Down by the [D]river" in text, text)
    }

    @Test
    fun `a capo switched off in the library is a note over the chords as they are written`() {
        val song = OnSongFile.read("Riverlight\nKey: G\nCapo: 2\n\n[G]Down by the [D]river", "x", details(title = "Riverlight", isCapoOff = true))

        assertEquals(null, ChordProParser.parseMetadata(song.text).capo)
        assertTrue("{key: G}\n{comment: Capo 2}" in song.text && "[G]Down by the [D]river" in song.text, song.text)
        assertEquals(0, song.capo)
    }

    @Test
    fun `a header of nothing but labels of its own is read in time in proportion to it`() {
        assertTakesTimeInProportion(wholeSize = 64_000, inputOf = { size -> "Riverlight\nKey: G\n" + "Mood: calm\n".repeat(size) + "\n[G]Down by the [D]river" }) { read(it) }
    }

    private fun details(
        title: String? = null,
        artist: String? = null,
        key: String? = null,
        capo: Int? = null,
        isCapoOff: Boolean = false,
        keywords: String? = null,
    ) = OnSongFile.Details(title = title, artist = artist, key = key, capo = capo, isCapoOff = isCapoOff, tempo = null, time = null, duration = null, copyright = null, keywords = keywords)

    private companion object {
        val SHEET = "G" + " ".repeat(11) + "D\nDown by the river"
    }

    @Test
    fun `a tag closed in a line is kept as it is while a styled part loses its mark`() {
        val text = read("Riverlight\nThe Invented Band\n\n[G]Down <b>by</b> the <i>[D]river</i> </softly sung>")

        assertTrue("[G]Down <b>by</b> the <i>[D]river</i> softly sung" in text, text)
    }
}
