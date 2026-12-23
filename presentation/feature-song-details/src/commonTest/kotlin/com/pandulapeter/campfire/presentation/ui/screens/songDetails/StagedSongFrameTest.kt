/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class StagedSongFrameTest {

    private val everything = SongLook(
        shouldShowChords = true,
        hasChordDiagrams = true,
        hasScaleSuggestions = true,
        showsDegrees = true,
        chordSpelling = UserPreferences.ChordSpelling(accidentals = UserPreferences.Accidentals.ORIGINAL, notation = Notation.STANDARD),
        shouldNumberSections = false,
        shouldShowTempo = true,
        isFoldable = true,
        headsUnnamedSections = true,
        offersBacking = true,
        areChordsInline = false,
        hasChordBackgrounds = false,
    )

    private val labels = DefaultSectionLabels(
        verse = "Verse",
        chorus = "Chorus",
        bridge = "Bridge",
        tab = "Tab",
        grid = "Grid",
        intro = "Intro",
        preChorus = "Pre-chorus",
        solo = "Solo",
        outro = "Outro",
        abc = "ABC notation",
        lilyPond = "LilyPond",
        svg = "SVG",
    )

    @Test
    fun `switching the chords off takes everything they bring`() {
        val parts = leavingPartsOf(everything, everything.copy(shouldShowChords = false, hasChordDiagrams = false))
        assertTrue(parts.chords && parts.chordsSection)
        assertFalse(parts.timing)
    }

    @Test
    fun `switching the diagrams off keeps the chords over the lyrics`() {
        val parts = leavingPartsOf(everything, everything.copy(hasChordDiagrams = false))
        assertFalse(parts.chords)
        assertTrue(parts.chordsSection)
    }

    private fun lookWith(chordDiagrams: ChordDiagrams?) = songLookOf(
        frame = SongFrame(
            model = prepareSongLyrics(ChordProParser.parse("[Am]One"), shouldShowChords = true, labels = labels),
            playingControls = null,
            chordDiagrams = chordDiagrams,
            scaleSuggestions = null,
            shouldShowTempo = true,
            foldedSections = emptySet(),
            onFoldToggled = null,
            headsUnnamedSections = true,
            areChordsInline = false,
            hasChordBackgrounds = false,
        ),
        shouldShowChords = true,
        showsDegrees = false,
        chordSpelling = everything.chordSpelling,
        shouldNumberSections = false,
    )

    @Test
    fun `switching the diagrams off with the tuner in the dock’s card takes the placed diagrams away`() {
        val before = lookWith(ChordDiagrams(tuning = ChordTuning.standard(ChordInstrument.GUITAR)))
        val after = lookWith(ChordDiagrams(tuning = null))
        assertNotEquals(before, after)
        assertTrue(leavingPartsOf(before, after).chordsSection)
    }

    @Test
    fun `an instrument card without diagrams is no diagrams`() {
        assertFalse(lookWith(ChordDiagrams(tuning = null)).hasChordDiagrams)
    }

    @Test
    fun `moving the chords among the words and back takes them alone`() {
        val inline = everything.copy(areChordsInline = true)
        listOf(leavingPartsOf(everything, inline), leavingPartsOf(inline, everything)).forEach { parts ->
            assertTrue(parts.chordLooks)
            assertFalse(parts.chordBackgrounds)
            assertTrue(parts.copy(chordLooks = false).isEmpty)
        }
        assertTrue(bringsChords(everything, inline) && bringsChords(inline, everything))
        assertTrue(bringsChords(everything.copy(shouldShowChords = false), everything))
        assertFalse(bringsChords(everything, everything.copy(shouldNumberSections = true)))
    }

    @Test
    fun `putting the chords on backgrounds and back takes them alone`() {
        val onBackgrounds = everything.copy(hasChordBackgrounds = true)
        listOf(leavingPartsOf(everything, onBackgrounds), leavingPartsOf(onBackgrounds, everything)).forEach { parts ->
            assertTrue(parts.chordLooks && parts.chordBackgrounds)
            assertTrue(parts.copy(chordLooks = false, chordBackgrounds = false).isEmpty)
        }
        assertTrue(bringsChords(everything, onBackgrounds) && bringsChords(onBackgrounds, everything))
    }

    @Test
    fun `inline chords switched off leave as chords and move nowhere`() {
        val parts = leavingPartsOf(everything.copy(areChordsInline = true), everything.copy(shouldShowChords = false))
        assertTrue(parts.chords)
        assertFalse(parts.chordLooks)
    }

    @Test
    fun `switching scale suggestions off takes nothing off the page`() =
        assertTrue(leavingPartsOf(everything, everything.copy(hasScaleSuggestions = false)).isEmpty)

    @Test
    fun `switching something on takes nothing away`() {
        val shown = everything.copy(shouldShowChords = false, hasChordDiagrams = false, shouldShowTempo = false, isFoldable = false)
        assertTrue(leavingPartsOf(shown, everything).isEmpty)
    }

    @Test
    fun `a change of spelling takes nothing away`() {
        val parts = leavingPartsOf(everything, everything.copy(chordSpelling = everything.chordSpelling.copy(accidentals = UserPreferences.Accidentals.FLATS)))
        assertTrue(parts.isEmpty)
    }

    @Test
    fun `read only mode takes the fold chevrons away and nothing else`() {
        val parts = leavingPartsOf(everything, everything.copy(isFoldable = false))
        assertTrue(parts.foldChevrons)
        assertTrue(parts.copy(foldChevrons = false).isEmpty)
    }
}
