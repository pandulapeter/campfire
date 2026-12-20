/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.data.model.song.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Save to song for a guitarist, over files that say the capo and the tempo for some instruments only. */
class SongFileWritesTest {

    /** [text] saved by a guitarist at [capo], with the capo each reader reads in what is written: guitar, ukulele, nobody. */
    private fun savedAtCapo(text: String, capo: Int): Pair<String, Triple<Int, Int, Int>> {
        val written = assertNotNull(SongAsPlayed(semitones = 0, capo = capo, tempo = null, transposition = 0, preferFlats = null).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
        return written to Triple(capoOf(written, GUITAR), capoOf(written, UKULELE), capoOf(written, null))
    }

    @Test
    fun `a guitar’s own capo line is the one a guitarist’s save rewrites`() {
        val (written, capos) = savedAtCapo("{title: S}\n{capo-guitar: 5}\n[G]la\n", 3)
        assertEquals("{title: S}\n{capo-guitar: 3}\n[G]la\n", written)
        assertEquals(Triple(3, 0, 0), capos)
        assertEquals(Triple(0, 0, 0), savedAtCapo("{title: S}\n{capo-guitar: 5}\n[G]la\n", 0).second)
    }

    @Test
    fun `the other instruments’ capo lines stay as they are and the key is the chords’ for every reader`() {
        val text = "{title: S}\n{key: G}\n{capo-guitar: 5}\n{capo-ukulele: 0}\n[G]la\n"
        val (written, capos) = savedAtCapo(text, 3)
        assertEquals(Triple(3, 0, 0), capos)
        assertTrue("{capo-ukulele: 0}" in written)
        val (atZero, zeroCapos) = savedAtCapo(text, 0)
        assertEquals(Triple(0, 0, 0), zeroCapos)
        assertTrue("{capo-ukulele: 0}" in atZero)
    }

    @Test
    fun `a capo a guitarist reads from the plain line is saved in the plain line for everyone`() {
        val text = "{title: S}\n{capo: 1}\n{capo-guitar: 5}\n[G]la\n"
        assertEquals("{title: S}\n{capo: 3}\n{capo-guitar: 5}\n[G]la\n" to Triple(3, 3, 3), savedAtCapo(text, 3))
        assertEquals("{title: S}\n{capo: 0}\n{capo-guitar: 5}\n[G]la\n" to Triple(0, 0, 0), savedAtCapo(text, 0))
    }

    @Test
    fun `a guitar’s line above the plain one is saved alone and the others keep the plain one`() {
        val text = "{title: S}\n{capo-guitar: 5}\n{capo: 1}\n[G]la\n"
        assertEquals("{title: S}\n{capo-guitar: 3}\n{capo: 1}\n[G]la\n" to Triple(3, 1, 1), savedAtCapo(text, 3))
        assertEquals("{title: S}\n{capo-guitar: 0}\n{capo: 1}\n[G]la\n" to Triple(0, 1, 1), savedAtCapo(text, 0))
    }

    @Test
    fun `a guitar’s line above the title is saved where it stands`() {
        val text = "{capo-guitar: 5}\n{title: S}\n[G]la\n"
        assertEquals("{capo-guitar: 3}\n{title: S}\n[G]la\n" to Triple(3, 0, 0), savedAtCapo(text, 3))
        assertEquals("{title: S}\n[G]la\n" to Triple(0, 0, 0), savedAtCapo(text, 0))
    }

    @Test
    fun `a plain capo is saved for everyone`() {
        val text = "{title: S}\n{capo: 2}\n[G]la\n"
        assertEquals("{title: S}\n{capo: 3}\n[G]la\n" to Triple(3, 3, 3), savedAtCapo(text, 3))
        assertEquals("{title: S}\n[G]la\n" to Triple(0, 0, 0), savedAtCapo(text, 0))
    }

    @Test
    fun `a guitar’s own tempo line is the one a guitarist’s tempo rewrites`() {
        val text = "{title: S}\n{tempo-guitar: 100}\n[G]la\n"
        val written = SongAsPlayed(semitones = 0, capo = null, tempo = 97, transposition = 0, preferFlats = null).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text))
        assertEquals("{title: S}\n{tempo-guitar: 97}\n[G]la\n", written)
        assertEquals(97, tempoOf(written!!, GUITAR))
        assertNull(tempoOf(written, UKULELE))
        assertNull(tempoOf(written, null))
    }

    @Test
    fun `a tempo with no number is saved as the number the page plays`() {
        val text = "{title: S}\n{tempo: fast}\n[G]la\n"
        val written = SongAsPlayed(semitones = 0, capo = null, tempo = 97, transposition = 0, preferFlats = null).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text))
        assertEquals("{title: S}\n{tempo: 97}\n[G]la\n", written)
    }

    @Test
    fun `nothing is saved over a file that no longer says what the screen played or where nothing changes`() {
        val text = "{title: S}\n{capo: 2}\n[G]la\n"
        val asPlayed = SongAsPlayed(semitones = 0, capo = 3, tempo = null, transposition = 0, preferFlats = null)
        assertNull(asPlayed.writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text).copy(capo = 1)))
        assertNull(asPlayed.writtenInto(SongFileReadings("{title: S}\n{capo: 3}\n[G]la\n", GUITAR), songReadBy(GUITAR, "{title: S}\n{capo: 3}\n[G]la\n")))
    }

    @Test
    fun `a guitarist’s capo is not saved where it would change what the others read from a line the guitar skips`() {
        val text = "{title: S}\n{capo-guitar!: 2}\n[G]la\n"
        assertNull(SongAsPlayed(semitones = 0, capo = 3, tempo = null, transposition = 0, preferFlats = null).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
    }

    @Test
    fun `a tempo is not saved where a change of tempo in the body is written for some instruments only`() {
        val text = "{title: S}\n{tempo: 100}\n[G]la\n{tempo-guitar: 150}\n[C]la\n"
        assertNull(tempoMove(120).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
    }

    @Test
    fun `a tempo is not saved where a change in the body would leave the metronome’s range or fall onto the song’s own`() {
        val text = "{title: S}\n{tempo: 100}\n[G]la\n{tempo: 67}\n[C]la\n{tempo: 101}\n[D]la\n"
        assertNull(tempoMove(40).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
        assertNull(tempoMove(44).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
        assertNotNull(tempoMove(60).writtenInto(SongFileReadings(text, GUITAR), songReadBy(GUITAR, text)))
    }

    @Test
    fun `values tried one after another against a file are written as each would be alone`() {
        val texts = listOf(
            "{title: S}\n{key: A}\n{capo: 2}\n{tempo: 100}\n[G]la [C]la [D]la\n{tempo: 50}\n[G]la\n",
            "{title: S}\n{capo-guitar: 5}\n{capo: 1}\n{tempo-ukulele!: 100}\n{start_of_pre-chorus}\n[G]la\n{end_of_pre-chorus}\n",
            "{title: S}\n{capo-guitar!: 2}\n{tempo: 100}\n[G]la\n{tempo-bass: 150}\n[C]la\n",
        )
        val values = listOf(3, 0, 5, 3).map { SongAsPlayed(semitones = it, capo = it, tempo = null, transposition = it, preferFlats = null) } +
            listOf(60, 120, 60).map(::tempoMove)
        for (text in texts) {
            val file = SongFileReadings(text, GUITAR)
            val song = songReadBy(GUITAR, text)
            assertEquals(values.map { it.writtenInto(SongFileReadings(text, GUITAR), song) }, values.map { it.writtenInto(file, song) }, text)
        }
    }

    private fun tempoMove(bpm: Int) = SongAsPlayed(semitones = 0, capo = null, tempo = bpm, transposition = 0, preferFlats = null)

    private fun capoOf(text: String, selectors: List<String>?) = ChordProParser.parseMetadata(text.readBy(selectors)).capo ?: 0

    private fun tempoOf(text: String, selectors: List<String>?) = ChordProTempo.parse(ChordProParser.parseMetadata(text.readBy(selectors)).tempo)

    /** The song as the library lists it for the reader of [selectors]: its capo and tempo as they read [text]. */
    private fun songReadBy(selectors: List<String>, text: String) = Song(
        fileName = "song.cho", title = "S", artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0L, size = 0L,
        tempo = tempoOf(text, selectors), capo = ChordProParser.parseMetadata(text.readBy(selectors)).capo,
    )

    private companion object {
        val GUITAR = listOf("guitar")
        val UKULELE = listOf("ukulele")
    }
}
