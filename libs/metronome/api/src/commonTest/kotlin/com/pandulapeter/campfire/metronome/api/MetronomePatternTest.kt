/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api

import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.AccompanimentHit
import com.pandulapeter.campfire.metronome.api.model.AccompanimentTrack
import com.pandulapeter.campfire.metronome.api.model.BeatLevel.MUTED
import com.pandulapeter.campfire.metronome.api.model.BeatLevel.NORMAL
import com.pandulapeter.campfire.metronome.api.model.InstrumentHit
import com.pandulapeter.campfire.metronome.api.model.InstrumentVoice
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.Subdivision
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MetronomePatternTest {

    @Test
    fun `a default pattern sounds`() = assertTrue(MetronomePattern(bpm = 120).canSound)

    @Test
    fun `a pattern at zero volume is silent`() {
        assertFalse(MetronomePattern(bpm = 120, volume = 0f).canSound)
        assertFalse(MetronomePattern(bpm = 120, beatLevels = listOf(NORMAL, NORMAL, NORMAL, NORMAL), volume = 0f).canSound)
    }

    @Test
    fun `a pattern with every beat muted is silent`() {
        val muted = listOf(MUTED, MUTED, MUTED, MUTED)
        assertFalse(MetronomePattern(bpm = 120, timeSignature = TimeSignature(4, 4), beatLevels = muted).canSound)
        assertFalse(
            MetronomePattern(
                bpm = 120,
                timeSignature = TimeSignature(4, 4),
                beatLevels = muted,
                subdivision = Subdivision.SIXTEENTHS,
            ).canSound,
        )
    }

    @Test
    fun `a pattern at zero volume can still be felt`() {
        assertTrue(MetronomePattern(bpm = 120, volume = 0f).canBeFelt)
        assertFalse(
            MetronomePattern(bpm = 120, timeSignature = TimeSignature(4, 4), beatLevels = listOf(MUTED, MUTED, MUTED, MUTED)).canBeFelt,
        )
    }

    @Test
    fun `one audible beat makes a pattern sound at any volume`() = assertTrue(
        MetronomePattern(
            bpm = 120,
            timeSignature = TimeSignature(4, 4),
            beatLevels = listOf(MUTED, MUTED, NORMAL, MUTED),
            volume = 0.01f,
        ).canSound,
    )

    @Test
    fun `a drum hit of no key the drums have sounds nothing`() {
        fun drums(vararg keys: Int) = MetronomePattern(
            bpm = 120,
            volume = 0f,
            accompaniment = Accompaniment(
                tracks = listOf(AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(keys.toList(), 100, voice = InstrumentVoice.DRUMS))))),
                bars = 1,
            ),
        )
        assertFalse(drums(60, 61).canSound)
        assertTrue(drums(60, 36).canSound)
    }

    @Test
    fun `a short list of beat levels is padded from the defaults`() = assertTrue(
        MetronomePattern(bpm = 120, timeSignature = TimeSignature(4, 4), beatLevels = listOf(MUTED)).canSound,
    )

    @Test
    fun `a long list of beat levels is cut to the bar`() = assertFalse(
        MetronomePattern(bpm = 120, timeSignature = TimeSignature(3, 4), beatLevels = listOf(MUTED, MUTED, MUTED, NORMAL)).canSound,
    )

    @Test
    fun `a backing with its clicks off still sounds but is felt only by its clicks`() {
        val muted = listOf(MUTED, MUTED, MUTED, MUTED)
        assertTrue(MetronomePattern(bpm = 120, accompaniment = backing, isClickSounding = false).canSound)
        assertTrue(MetronomePattern(bpm = 120, beatLevels = muted, volume = 0f, accompaniment = backing).canSound)
        assertFalse(MetronomePattern(bpm = 120, beatLevels = muted, accompaniment = backing).canBeFelt)
        assertFalse(MetronomePattern(bpm = 120, accompaniment = backing, isClickSounding = false).canBeFelt)
        assertTrue(MetronomePattern(bpm = 120, volume = 0f, accompaniment = backing).canBeFelt)
    }

    @Test
    fun `clicks switched off sound nothing without a backing`() = assertFalse(MetronomePattern(bpm = 120, isClickSounding = false).canSound)

    @Test
    fun `a backing of muted tracks or silent hits sounds nothing`() {
        val mutedTrack = backing.copy(tracks = backing.tracks.map { it.copy(level = 0f) })
        val silentHits = Accompaniment(listOf(AccompanimentTrack(listOf(AccompanimentHit(0, InstrumentHit(notes = emptyList(), durationMillis = 100))))), bars = 1)
        listOf(mutedTrack, silentHits).forEach { assertFalse(MetronomePattern(bpm = 120, accompaniment = it, isClickSounding = false).canSound) }
    }

    private val backing = Accompaniment(
        tracks = listOf(AccompanimentTrack(listOf(AccompanimentHit(tick = 0, hit = InstrumentHit(notes = listOf(36), durationMillis = 100, voice = InstrumentVoice.DRUMS))))),
        bars = 1,
    )
}
