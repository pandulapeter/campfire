/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingDraftTextTest {

    private val folk = BackingStyle(
        name = "Folk",
        tracks = listOf(
            BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false), BackingStep.Rest)))),
            BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold)))),
        ),
    )
    private val pad = BackingStyle(name = "Pad", tracks = listOf(BackingTrack(name = null, instrument = "pad", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Sustain))))))

    @Test
    fun `a starting draft plays its style as a copy of its own at its tempo in 4 4`() = runTest {
        val text = BackingDraftText.of(bpm = 96, style = folk)
        assertEquals(folk.normalized(), BackingDraftText.styleOf(text))
        assertEquals(96, BackingDraftText.tempoOf(text))
        assertEquals(TimeSignature.COMMON_TIME, BackingDraftText.timeSignatureOf(text))
        val loop = backingLoopOf(BackingSource(text), storedShapes = emptyMap(), referencePitch = 440)
        assertEquals(BackingStyleKind.CUSTOM, loop?.styleKind)
        assertEquals(96, loop?.bpm)
    }

    @Test
    fun `a draft with no style reads none and plays at the default tempo it is written with`() {
        val text = BackingDraftText.of(bpm = 120, style = null)
        assertNull(BackingDraftText.styleOf(text))
        assertEquals(120, BackingDraftText.tempoOf(text))
    }

    @Test
    fun `a tempo is written over the header’s own and nothing else changes`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val faster = BackingDraftText.withTempo(text, 140)
        assertEquals(140, BackingDraftText.tempoOf(faster))
        assertEquals(text.replace("{tempo: 120}", "{tempo: 140}"), faster)
    }

    @Test
    fun `picking another style leaves one style in the draft and keeps the tempo and the grid`() {
        val grid = "| Am . . . | F . . . |"
        val draft = BackingDraftText.of(bpm = 88, style = folk).replace(BackingDraftText.STARTING_GRID, grid)
        val text = BackingDraftText.withStyle(draft, pad)
        assertEquals(listOf(pad.normalized()), ChordProBacking.stylesIn(text))
        assertEquals(pad.normalized(), BackingDraftText.styleOf(text))
        assertEquals(88, BackingDraftText.tempoOf(text))
        assertTrue(text.contains(grid))
        assertEquals(text, BackingDraftText.withStyle(text, pad))
        assertEquals(listOf(folk.normalized()), ChordProBacking.stylesIn(BackingDraftText.withStyle(text, folk)))
    }

    @Test
    fun `an edited style is written over the draft’s copy and writing it again changes nothing`() {
        val text = BackingDraftText.of(bpm = 120, style = folk)
        val edited = folk.copy(tracks = folk.tracks.take(1))
        val once = BackingDraftText.withEditedStyle(text, edited)
        assertEquals(edited.normalized(), BackingDraftText.styleOf(once))
        assertEquals(once, BackingDraftText.withEditedStyle(once, edited))
        assertTrue(once.contains(BackingDraftText.STARTING_GRID))
    }
}
