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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongAsPlayedTest {

    private val guitar = testPreferences().copy(instrument = UserPreferences.Instrument.GUITAR)
    private val keyboard = testPreferences().copy(instrument = UserPreferences.Instrument.KEYBOARD)

    /** G shapes at the second fret, which sound in A. */
    private val capoChart = "{title: Song}\n{key: G}\n{capo: 2}\n[G]One [C]two\n"

    private fun playback(transposition: Int = 0, capo: Int = 2, bpm: Int? = null, capoKeepsKey: Boolean = false) = SongPlayback(
        transposition = transposition,
        capo = EffectiveCapo(fret = capo, songFret = 2),
        tempo = if (bpm == null) {
            EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.DEFAULT, songBpm = 120)
        } else {
            EffectiveTempo(bpm = bpm, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 120)
        },
        capoKeepsKey = capoKeepsKey,
    )

    private fun asPlayed(playback: SongPlayback, preferences: UserPreferences = guitar) = songAsPlayedOf(playback, preferences)?.applyTo(capoChart)

    @Test
    fun `a song played as its file says is not rewritten`() {
        assertNull(songAsPlayedOf(playback(), guitar))
        assertNull(songAsPlayedOf(playback(capo = 4, capoKeepsKey = true).copy(capo = EffectiveCapo(fret = 2, songFret = 2)), guitar))
    }

    @Test
    fun `an override a switch hides is not written`() {
        assertNull(songAsPlayedOf(playback(transposition = 2, capo = 4), guitar.copy(areChordsEnabled = false)))
        assertNull(songAsPlayedOf(playback(bpm = 90), guitar.copy(isMetronomeEnabled = false)))
        assertEquals(
            "{title: Song}\n{key: G}\n{capo: 2}\n{tempo: 90}\n[G]One [C]two\n",
            asPlayed(playback(transposition = 2, bpm = 90), guitar.copy(areChordsEnabled = false)),
        )
    }

    @Test
    fun `the key a setlist shows without the chords is written and its hidden capo is not`() {
        val lyricsOnly = guitar.copy(areChordsEnabled = false)
        assertEquals("A", assertNotNull(songAsPlayedOf(playback(transposition = 2), lyricsOnly, isKeyShown = true)).applyTo("{key: G}\n{capo: 2}\n").substringAfter("{key: ").substringBefore('}'))
        assertNull(assertNotNull(songAsPlayedOf(playback(transposition = 2, capo = 4), lyricsOnly, isKeyShown = true)).capo)
    }

    @Test
    fun `the key a setlist shows without the chords is moved into the file by its transposition alone`() {
        val lyricsOnly = guitar.copy(areChordsEnabled = false)
        fun saved(playback: SongPlayback, isKeyShown: Boolean = true) = songSaveOf(playback, lyricsOnly, SongSavePart.EVERYTHING, isKeyShown)
        assertEquals(2, saved(playback(transposition = 2))?.semitones)
        assertNull(saved(playback(transposition = 2), isKeyShown = false))
        // The hidden capo stays an override, so the pitch it raises the song by is not written as well.
        assertNull(saved(playback(capo = 4)))
        val withCapo = assertNotNull(saved(playback(transposition = 2, capo = 4)))
        assertEquals(2, withCapo.semitones)
        assertEquals(2, withCapo.transposition)
        assertNull(withCapo.capo)
        // Nor does one that happens to cancel the transposition leave nothing to write.
        assertEquals(-2, saved(playback(transposition = -2, capo = 4))?.semitones)
    }

    @Test
    fun `a transposition moves the chords and the key - the capo staying`() =
        assertEquals("{title: Song}\n{key: A}\n{capo: 2}\n[A]One [D]two\n", asPlayed(playback(transposition = 2)))

    @Test
    fun `a transposition moves the note of a key saying more and keeps the rest`() = assertEquals(
        "{title: Song}\n{key: A (capo 2, sounds in A)}\n{capo: 2}\n[A]One [D]two\n",
        assertNotNull(songAsPlayedOf(playback(transposition = 2), guitar)).applyTo(capoChart.replace("{key: G}", "{key: G (capo 2, sounds in A)}")),
    )

    @Test
    fun `a transposition moves a key change written in Latin in Latin`() = assertEquals(
        "{title: Song}\n{key: A}\n{capo: 2}\n[A]One [D]two\n{key: Mi mayor}\n[E]three\n",
        assertNotNull(songAsPlayedOf(playback(transposition = 2), guitar)).applyTo("$capoChart{key: Re mayor}\n[D]three\n"),
    )

    @Test
    fun `a capo that raises the pitch is written over the same shapes`() =
        assertEquals("{title: Song}\n{key: G}\n{capo: 4}\n[G]One [C]two\n", asPlayed(playback(capo = 4)))

    @Test
    fun `a capo that keeps the key is written over the shapes it is played with so the file still sounds in A`() {
        assertEquals("{title: Song}\n{key: F}\n{capo: 4}\n[F]One [Bb]two\n", asPlayed(playback(capo = 4, capoKeepsKey = true)))
        // Taken off, the A is played open and the file names no capo.
        assertEquals("{title: Song}\n{key: A}\n[A]One [D]two\n", asPlayed(playback(capo = 0, capoKeepsKey = true)))
    }

    @Test
    fun `a key naming what sounds above the file’s capo is written as the chords’ own under another capo`() {
        // G shapes at the second fret, keyed by the A they sound in.
        val soundingChart = "{title: Song}\n{key: A}\n{capo: 2}\n[G]One [C]two [D]three [G]four\n"
        fun written(playback: SongPlayback) = assertNotNull(songAsPlayedOf(playback, guitar)).applyTo(soundingChart)
        assertEquals("{title: Song}\n{key: G}\n[G]One [C]two [D]three [G]four\n", written(playback(capo = 0)))
        assertEquals("{title: Song}\n{key: G}\n{capo: 4}\n[G]One [C]two [D]three [G]four\n", written(playback(capo = 4)))
        assertEquals("{title: Song}\n{key: A}\n[A]One [D]two [E]three [A]four\n", written(playback(capo = 0, capoKeepsKey = true)))
        // The file's own capo played, its key stays the one that sounds.
        assertEquals("{title: Song}\n{key: B}\n{capo: 2}\n[A]One [D]two [E]three [A]four\n", written(playback(transposition = 2)))
    }

    @Test
    fun `a file in Latin chord names is moved as its page is`() = assertEquals(
        "{title: Song}\n{key: D}\n[D]One [A]two [Bm]three\n",
        assertNotNull(songAsPlayedOf(playback(transposition = 2), guitar)).applyTo("{title: Song}\n{key: Do}\n[Do]One [Sol]two [Lam]three\n"),
    )

    @Test
    fun `a keyboard player who keeps the key and changes nothing shown rewrites nothing`() {
        assertNull(songAsPlayedOf(playback(capo = 2, capoKeepsKey = true), keyboard))
        assertNull(songAsPlayedOf(playback(capo = 4, capoKeepsKey = true), keyboard))
        assertNull(songAsPlayedOf(playback(capo = 4, capoKeepsKey = true).copy(capo = EffectiveCapo(fret = 4, songFret = 0)), keyboard))
    }

    @Test
    fun `a keyboard player who keeps the key moves the chords by the transposition alone - the file’s capo staying`() {
        val asPlayed = assertNotNull(songAsPlayedOf(playback(transposition = 2, capo = 4, capoKeepsKey = true), keyboard))
        assertNull(asPlayed.capo)
        assertEquals("{title: Song}\n{key: A}\n{capo: 2}\n[A]One [D]two\n", asPlayed.applyTo(capoChart))
    }

    @Test
    fun `a tempo alone is written - the chords keeping their spelling`() {
        val flats = guitar.copy(chordSpelling = guitar.chordSpelling.copy(accidentals = UserPreferences.Accidentals.FLATS))
        val written = assertNotNull(songAsPlayedOf(playback(bpm = 96), flats)).applyTo("{title: Song}\n{capo: 2}\n[A#]One\n")
        assertTrue("{tempo: 96}" in written, written)
        assertTrue("[A#]One" in written, written)
    }

    @Test
    fun `only the songs named are rewritten`() {
        val rewrite = mapOf("a.cho" to SongAsPlayed(semitones = 2, capo = null, tempo = null, transposition = 2, preferFlats = null))
        assertEquals("[A]la", rewrite.rewritten("a.cho", "[G]la"))
        assertEquals("[G]la", rewrite.rewritten("b.cho", "[G]la"))
    }

    private fun atTempo(bpm: Int, text: String) = assertNotNull(songAsPlayedOf(playback(bpm = bpm), guitar)).applyTo(text)

    @Test
    fun `a later tempo is scaled with the one played as the page plays it`() = assertEquals(
        "{title: Song}\n{tempo: 110}\n[G]One\n{tempo: 55}\n[C]two\n",
        atTempo(110, "{title: Song}\n{tempo: 120}\n[G]One\n{tempo: 60}\n[C]two\n"),
    )

    @Test
    fun `a later tempo stays as written where the tempo is not overridden`() {
        val written = assertNotNull(songAsPlayedOf(playback(transposition = 2), guitar))
            .applyTo("{title: Song}\n{tempo: 120}\n[G]One\n{tempo: 60}\n[C]two\n")
        assertEquals("{title: Song}\n{tempo: 120}\n[A]One\n{tempo: 60}\n[D]two\n", written)
    }

    @Test
    fun `a later tempo with no number is kept as written`() = assertEquals(
        "{title: Song}\n{tempo: 110}\n[G]One\n{tempo: fast}\n[C]two\n",
        atTempo(110, "{title: Song}\n{tempo: 120}\n[G]One\n{tempo: fast}\n[C]two\n"),
    )

    @Test
    fun `a song whose tempo is its first change in the body is scaled once`() = assertEquals(
        "{title: Song}\n[G]One\n{tempo: 110}\n[C]two\n{tempo: 55}\n[D]three\n",
        atTempo(110, "{title: Song}\n[G]One\n{tempo: 120}\n[C]two\n{tempo: 60}\n[D]three\n"),
    )

    @Test
    fun `an unreadable opening tempo leaves its changes as written`() = assertEquals(
        "{title: Song}\n{tempo: 110}\n[G]One\n{tempo: 60}\n[C]two\n",
        atTempo(110, "{title: Song}\n{tempo: fast}\n[G]One\n{tempo: 60}\n[C]two\n"),
    )

    @Test
    fun `a change the metronome’s range holds at its own number keeps its spelling`() = assertEquals(
        "{title: Song}\n{tempo: 110}\n[G]One\n{tempo: 30 bpm}\n[C]two\n",
        atTempo(110, "{title: Song}\n{tempo: 120}\n[G]One\n{tempo: 30 bpm}\n[C]two\n"),
    )

    @Test
    fun `the Tempo sheet’s save writes the tempo alone - its later changes scaled and the key and capo kept`() {
        val played = assertNotNull(songAsPlayedOf(playback(transposition = 2, capo = 4, bpm = 110), guitar)?.tempoAlone())
        assertEquals(
            "{title: Song}\n{key: G}\n{capo: 2}\n{tempo: 110}\n[G]One [C]two\n",
            played.applyTo("{title: Song}\n{key: G}\n{capo: 2}\n[G]One [C]two\n"),
        )
        assertEquals(
            "{title: Song}\n{tempo: 110}\n[G]One\n{tempo: 55}\n[C]two\n",
            played.applyTo("{title: Song}\n{tempo: 120}\n[G]One\n{tempo: 60}\n[C]two\n"),
        )
        assertNull(songAsPlayedOf(playback(transposition = 2), guitar)?.tempoAlone())
    }

    @Test
    fun `the Playing sheet’s save moves the chords and the capo and leaves the tempo as the file has it`() {
        val played = assertNotNull(songAsPlayedOf(playback(transposition = 2, capo = 3, bpm = 110), guitar)?.withoutTempo())
        assertEquals("{title: Song}\n{key: A}\n{capo: 3}\n{tempo: 90}\n[A]One [D]two\n", played.applyTo("{title: Song}\n{key: G}\n{capo: 2}\n{tempo: 90}\n[G]One [C]two\n"))
        assertNull(songAsPlayedOf(playback(bpm = 110), guitar)?.withoutTempo())
    }

    @Test
    fun `a capo saved keeps the lines written for other instruments as they are`() {
        val played = assertNotNull(songAsPlayedOf(playback(capo = 3).copy(capo = EffectiveCapo(fret = 3, songFret = 0)), guitar)?.withoutTempo())
        assertEquals(
            "{title: Song}\n{capo: 3}\n{capo-ukulele: 5}\n[G]One\n",
            played.applyTo("{title: Song}\n{capo-ukulele: 5}\n[G]One\n"),
        )
        assertEquals(
            "{title: Song}\n{capo: 3}\n{capo-ukulele: 5}\n[G]One\n",
            played.applyTo("{title: Song}\n{capo: 1}\n{capo-ukulele: 5}\n[G]One\n"),
        )
    }

    @Test
    fun `each tempo saved leaves the song playing every section at the tempo it played`() {
        var text = "{title: Song}\n{tempo: 100}\n[G]One\n{tempo: 150}\n[C]two\n"
        listOf(97, 103, 97, 100).forEach { bpm ->
            val played = sectionTempos(ChordProParser.parse(text).withTempo(bpm))
            text = atTempo(bpm, text)
            assertEquals(played, sectionTempos(ChordProParser.parse(text)))
        }
        // Each save is what played, rounded to a whole tempo, so steps away and back can land a beat off the start.
        assertEquals("{title: Song}\n{tempo: 100}\n[G]One\n{tempo: 151}\n[C]two\n", text)
    }

    private fun sectionTempos(song: ChordProSong) = song.blocks.filterIsInstance<ChordProBlock.Timing>().map { it.tempo }
}
