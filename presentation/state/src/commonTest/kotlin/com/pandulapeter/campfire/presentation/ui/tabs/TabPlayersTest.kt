/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tabs

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.TabNotice
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TabPlayersTest {

    @Test
    fun `a staff that names nothing is in the standard tuning of the player’s instrument where that has as many strings`() {
        val ukulele = tabPlayerOf(Instrument.UKULELE, InstrumentTuning.UKULELE_LOW_G, ChordNotation.STANDARD)

        assertEquals(InstrumentTuning.UKULELE.strings, ukulele.assumedTuning(unnamed(4), null)?.strings)
        assertEquals("ukulele", ukulele.assumedTuning(unnamed(4), null)?.instrument)
    }

    @Test
    fun `a staff that names nothing is a bass’s of four or five strings and a guitar’s of six to eight elsewhere`() {
        val ukulele = tabPlayerOf(Instrument.UKULELE, InstrumentTuning.UKULELE, ChordNotation.STANDARD)

        assertEquals(listOf("bass_five_string", "guitar", "guitar_seven_string", "guitar_eight_string"), (5..8).map { ukulele.assumedTuning(unnamed(it), null)?.instrument })
        assertEquals("bass", tabPlayerOf(Instrument.GUITAR, InstrumentTuning.GUITAR, ChordNotation.STANDARD).assumedTuning(unnamed(4), null)?.instrument)
        assertNull(ukulele.assumedTuning(unnamed(3), null))
    }

    @Test
    fun `a tab’s selector names the instrument it is in the standard tuning of`() {
        val guitar = tabPlayerOf(Instrument.GUITAR, InstrumentTuning.GUITAR, ChordNotation.STANDARD)

        assertEquals(InstrumentTuning.MANDOLIN.strings, guitar.assumedTuning(unnamed(4), "mandolin")?.strings)
        assertEquals("bass", guitar.assumedTuning(unnamed(4), "ukulele_baritone")?.instrument)
    }

    @Test
    fun `a staff that names its strings is of the instrument whose open strings sound them`() {
        val guitar = tabPlayerOf(Instrument.GUITAR, InstrumentTuning.GUITAR, ChordNotation.STANDARD)
        val bass = tabPlayerOf(Instrument.BASS, InstrumentTuning.BASS, ChordNotation.STANDARD)

        assertEquals("ukulele", guitar.assumedTuning(pitchClasses(InstrumentTuning.UKULELE), null)?.instrument)
        assertEquals("mandolin", guitar.assumedTuning(pitchClasses(InstrumentTuning.MANDOLIN), null)?.instrument)
        assertEquals("bass", bass.assumedTuning(pitchClasses(InstrumentTuning.BASS), null)?.instrument)
        assertEquals("bass", guitar.assumedTuning(pitchClasses(InstrumentTuning.MANDOLIN), "bass")?.instrument)
        assertEquals("guitar", guitar.assumedTuning(pitchClasses(InstrumentTuning.GUITAR_HALF_STEP_DOWN), null)?.instrument)
        assertEquals("ukulele", guitar.assumedTuning(listOf(7, null, null, 9), null)?.instrument)
    }

    @Test
    fun `a twelve-string guitar is a guitar to the tabs`() {
        val twelveString = tabPlayerOf(Instrument.GUITAR_TWELVE_STRING, InstrumentTuning.GUITAR_DROP_D, ChordNotation.STANDARD)

        assertEquals(listOf("guitar_twelve_string", "guitar"), twelveString.selectors)
        assertEquals("guitar", twelveString.tuning?.instrument)
        assertEquals("guitar", twelveString.assumedTuning(unnamed(6), null)?.instrument)
    }

    @Test
    fun `only an instrument a tab cannot be played on hides the tabs`() {
        assertTrue(tabPlayerOf(Instrument.KEYBOARD, null, ChordNotation.STANDARD).hidesTabs)
        assertTrue(tabPlayerOf(Instrument.VIOLIN, InstrumentTuning.VIOLIN, ChordNotation.STANDARD).hidesTabs)
        assertFalse(tabPlayerOf(Instrument.OTHER, null, ChordNotation.STANDARD).hidesTabs)
    }

    @Test
    fun `a tab is moved for nobody where the player plays no fretted instrument`() =
        assertNull(tabPlayerOf(Instrument.OTHER, null, ChordNotation.STANDARD).tuning)

    @Test
    fun `strings are named in the reader’s notation`() {
        assertEquals("H", tabPlayerOf(Instrument.GUITAR, InstrumentTuning.GUITAR, ChordNotation.GERMAN).stringName(59))
    }

    @Test
    fun `the editor’s empty staff is one empty bar`() {
        assertEquals("E|----------------|", emptyTabStaffFor(Instrument.GUITAR, Instrument.GUITAR, ChordNotation.STANDARD).last())
    }

    @Test
    fun `the editor’s empty staff names the strings in the notation the field is typed in`() {
        assertEquals(listOf(" mi", " Si", "Sol", " Re", " La", " Mi"), emptyTabStaffFor(Instrument.GUITAR, Instrument.GUITAR, ChordNotation.LATIN).map { it.substringBefore('|') })
        assertEquals(listOf("e", "H", "G", "D", "A", "E"), emptyTabStaffFor(Instrument.GUITAR, Instrument.GUITAR, ChordNotation.GERMAN).map { it.substringBefore('|') })
    }

    @Test
    fun `a new tab starts as the standard strings of the instrument it is for - the player’s where it names none`() {
        val ukulele = emptyTabStaffFor(Instrument.UKULELE, Instrument.GUITAR, ChordNotation.STANDARD)
        val guitar = emptyTabStaffFor(Instrument.GUITAR, Instrument.UKULELE, ChordNotation.STANDARD)
        val unnamed = emptyTabStaffFor(null, Instrument.UKULELE, ChordNotation.STANDARD)
        val fretless = emptyTabStaffFor(null, Instrument.KEYBOARD, ChordNotation.STANDARD)

        assertEquals(listOf("A", "E", "C", "G"), ukulele.map { it.substringBefore('|') })
        assertEquals(listOf("e", "B", "G", "D", "A", "E"), guitar.map { it.substringBefore('|') })
        assertEquals(ukulele, unnamed)
        assertEquals(guitar, fretless)
    }

    @Test
    fun `a tab is offered for every instrument with frets and for no other`() {
        assertTrue(Instrument.BANJO in tabInstruments)
        assertTrue(Instrument.GUITAR_TWELVE_STRING in tabInstruments)
        assertFalse(Instrument.KEYBOARD in tabInstruments)
        assertFalse(Instrument.VIOLIN in tabInstruments)
        assertFalse(Instrument.OTHER in tabInstruments)
    }

    private val noticeLabels = TabNoticeLabels(
        octaveUp = "up",
        octaveDown = "down",
        otherInstrument = "other",
        notMoved = "as written",
        notMovedInstrument = "other, as written",
        hidden = "hidden",
        hiddenInstrument = "other, hidden",
        instruments = emptyMap(),
        svgNotShown = "SVG not shown",
    )

    @Test
    fun `a song is read with what is written for the reader’s instrument and without what is written for another`() {
        val text = "{capo-guitar: 5}\n{comment-ukulele: uke}\n{start_of_verse-guitar}\n[C]La\n{end_of_verse}"
        val reading = { instrument: Instrument -> TabReading(tabPlayerOf(instrument, null, ChordNotation.STANDARD), noticeLabels).readerTextOf(text) }

        assertEquals("{capo: 5}\n#\n{start_of_verse}\n[C]La\n{end_of_verse}", reading(Instrument.GUITAR_TWELVE_STRING))
        assertEquals("#\n{comment: uke}\n#\n#\n#", reading(Instrument.UKULELE))
        assertEquals("#\n#\n#\n#\n#", reading(Instrument.OTHER))
    }

    private fun unnamed(strings: Int) = List<Int?>(strings) { null }

    private fun pitchClasses(tuning: InstrumentTuning) = tuning.strings.map { it.mod(12) }

    @Test
    fun `sheet music’s tabs are fretted on the player’s strings above the capo and named in their notation`() {
        val tablature = TabReading(player = tabPlayerOf(Instrument.GUITAR, InstrumentTuning.GUITAR_DROP_D, ChordNotation.LATIN), labels = noticeLabels)
            .abcTablature(capo = 2)

        assertEquals(InstrumentTuning.GUITAR_DROP_D.strings, tablature.tuning)
        assertEquals(2, tablature.capo)
        assertEquals("Do", tablature.noteNames[0])
        assertEquals("Re", tablature.noteNames[2])
    }

    @Test
    fun `a notice names the instrument a tab is written for where it is not the reader’s`() {
        val labels = TabNoticeLabels(
            octaveUp = "up",
            octaveDown = "down",
            otherInstrument = "$INSTRUMENT tab, moved",
            notMoved = "as written",
            notMovedInstrument = "$INSTRUMENT tab, as written",
            hidden = "hidden",
            hiddenInstrument = "$INSTRUMENT tab hidden",
            instruments = mapOf("guitar" to "Guitar"),
            svgNotShown = "SVG not shown",
        )

        assertEquals("Guitar tab, moved", labels.describe(TabNotice(TabNotice.Kind.MOVED, instrument = "guitar")))
        assertEquals("down", labels.describe(TabNotice(TabNotice.Kind.MOVED, octaves = -1)))
        assertEquals("as written", labels.describe(TabNotice(TabNotice.Kind.NOT_MOVED)))
        assertEquals("Guitar tab hidden", labels.describe(TabNotice(TabNotice.Kind.HIDDEN, instrument = "guitar")))
        assertEquals("hidden", labels.describe(TabNotice(TabNotice.Kind.HIDDEN, instrument = "kazoo")))
    }

    @Test
    fun `the readings of one reader on two opens are equal`() {
        fun reading(tuning: InstrumentTuning) =
            TabReading(player = tabPlayerOf(Instrument.GUITAR, tuning, ChordNotation.STANDARD), labels = noticeLabels.copy())

        val reading = reading(InstrumentTuning.GUITAR)
        assertEquals(reading, reading(InstrumentTuning.GUITAR))
        assertEquals(reading.hashCode(), reading(InstrumentTuning.GUITAR).hashCode())
        assertNotEquals(reading, reading(InstrumentTuning.GUITAR_DROP_D))
    }
}
