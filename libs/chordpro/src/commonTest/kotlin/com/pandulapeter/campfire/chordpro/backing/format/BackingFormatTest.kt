/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing.format

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.model.SungOver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every frozen file of the format reads as it did, and a write that changes nothing, or one step, changes no other byte. */
class BackingFormatTest {

    private val texts = listOf(BackingFormatV1.SONG, BackingFormatV1.STYLE_FILE, BackingFormatV1.LATER, BackingFormatV1.REQUIRES)

    private fun steps(style: BackingStyle, track: Int) = (style.tracks[track].pattern as BackingPattern.Steps).bars

    @Test
    fun `version 1 song reads as the format says`() {
        val text = BackingFormatV1.SONG
        val song = ChordProParser.parse(text)
        assertEquals("Every token", ChordProBacking.styleNameOf(song))
        val (style, waltz) = ChordProBacking.stylesIn(text)
        assertEquals(Triple(4, 4, 60), Triple(style.beats, style.unit, style.swing))
        assertEquals(listOf("kick", "kick", "hat", "bass", "guitar", "guitar", "pad"), style.tracks.map { it.instrument })
        assertTrue(style.tracks[1].isFill && style.tracks[1].fills(style.tracks[0]))
        assertEquals("rhythm", style.tracks[4].name)
        assertEquals(BackingPattern.Strum, style.tracks[5].pattern)
        assertEquals(listOf(BackingStep.Sustain), steps(style, 6).single())
        assertEquals(
            listOf(BackingRole.ROOT, BackingRole.SECOND, BackingRole.THIRD, BackingRole.FOURTH, BackingRole.FIFTH, BackingRole.SIXTH, BackingRole.SEVENTH)
                .map { BackingStep.Note(it) } + BackingStep.Rest,
            steps(style, 3)[0],
        )
        assertEquals(BackingStep.Note(BackingRole.ROOT), steps(style, 3)[1][2])
        assertEquals(listOf(BackingStep.Upstroke, BackingStep.MutedStroke), steps(style, 4).single().subList(4, 6))
        assertTrue(style.isFullyRead && waltz.isFullyRead)
        assertEquals(listOf(BackingInstrument.BASS, BackingInstrument.KEYS), waltz.tracks.map { it.kind })
        assertEquals(listOf("Waltz", "boom-chuck"), ChordProGridSections.stylesOf(text))
        assertEquals(listOf("folk"), ChordProSungSections.stylesOf(text))
        assertEquals(
            listOf(SungOver("Chords", styleName = "folk", ordinal = 0, times = 2), SungOver("Intro", styleName = null, ordinal = 1)),
            ChordProSungSections.sectionsOf(text).mapNotNull { it.sungOver },
        )
        assertEquals(setOf("Every token", "Waltz", "boom-chuck", "folk"), ChordProBacking.styleReferencesIn(text))
    }

    @Test
    fun `version 1 style file and later content read as the format says`() {
        val libraryStyle = ChordProBacking.stylesIn(BackingFormatV1.STYLE_FILE).single()
        assertEquals(Triple("Library style", 6, 8), Triple(libraryStyle.name, libraryStyle.beats, libraryStyle.unit))
        val later = ChordProBacking.stylesIn(BackingFormatV1.LATER).single()
        assertEquals(listOf("humanize=\"0.2\""), later.attributes)
        assertEquals(BackingStep.Unknown("Q"), steps(later, 0).single()[2])
        assertEquals(BackingStep.Modified(BackingStep.Hit(isAccent = false), "x@60"), steps(later, 0).single()[4])
        assertEquals(8, steps(later, 1).single().size)
        assertNull(later.tracks[2].kind)
        assertEquals("octave=\"-1\" volume=\"0.8\"", later.tracks[3].attributes)
        assertFalse(later.needsNewerVersion)
        assertEquals(listOf("{x_campfire_accent: kick 1 3}"), later.otherLines)
        val beside = ChordProBacking.linesBesideStyles(BackingFormatV1.LATER)
        assertTrue("{x_campfire_future: label=\"Later\"}" in beside)
        assertFalse("{x_campfire_accent: kick 1 3}" in beside)
        assertEquals(setOf("Later"), ChordProBacking.styleReferencesIn(BackingFormatV1.LATER))
        val requires = ChordProBacking.stylesIn(BackingFormatV1.REQUIRES).single()
        assertTrue(requires.needsNewerVersion)
        assertEquals(BackingFormatV1.REQUIRES.trimEnd().lines(), requires.writtenLines)
    }

    @Test
    fun `writing an unchanged style of version 1 changes no byte`() {
        texts.forEach { text ->
            ChordProBacking.stylesIn(text).forEach { style -> assertEquals(text, ChordProBacking.withStyle(text, style)) }
        }
    }

    @Test
    fun `a one step edit of version 1 changes that line alone`() {
        texts.filter { it != BackingFormatV1.REQUIRES }.forEach { text ->
            val style = ChordProBacking.stylesIn(text).first()
            val track = style.tracks.indexOfFirst { it.kind != null && (it.pattern as? BackingPattern.Steps)?.bars?.flatten()?.all { step -> step.isEditable } == true }
            val bars = steps(style, track)
            val edited = style.copy(
                tracks = style.tracks.mapIndexed { index, it ->
                    if (index != track) it else it.copy(pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hold) + bars[0].drop(1)) + bars.drop(1)))
                },
            )
            val before = text.lines()
            val after = ChordProBacking.withStyle(text, edited).lines()
            assertEquals(before.size, after.size)
            assertEquals(1, before.indices.count { before[it] != after[it] }, text)
        }
    }

    @Test
    fun `an edit of a style needing a newer version changes no byte`() {
        val style = ChordProBacking.stylesIn(BackingFormatV1.REQUIRES).single()
        assertEquals(BackingFormatV1.REQUIRES, ChordProBacking.withStyle(BackingFormatV1.REQUIRES, style.copy(tracks = emptyList())))
    }
}
