/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hold
import com.pandulapeter.campfire.chordpro.backing.BackingStep.MutedStroke
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Unknown
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Upstroke
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The format of fills, strum strokes, and swing. */
class ChordProBackingFeelTest {

    private fun steps(vararg bars: List<BackingStep>) = BackingPattern.Steps(bars.toList())

    private fun styleOf(text: String) = ChordProBacking.styleIn(text, "A")!!

    @Test
    fun `an upstroke and a muted stroke are read and written as u and m`() {
        val text = "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\"}\n{x_campfire_track: guitar: x . x u . u x m}"
        val style = styleOf(text)
        assertEquals(steps(listOf(Hit(false), Rest, Hit(false), Upstroke, Rest, Upstroke, Hit(false), MutedStroke)), style.tracks.single().pattern)
        assertEquals(text, ChordProBacking.withStyle(text, style))
        val edited = style.copy(tracks = listOf(style.tracks.single().copy(pattern = steps(listOf(Upstroke, MutedStroke, Hold, Rest)))))
        assertEquals(edited.normalized(), styleOf(ChordProBacking.withStyle(text, edited)))
    }

    @Test
    fun `only the lowercase stroke tokens are strokes and the capitals stay a later version’s`() {
        val text = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: guitar: U M u m}"
        assertEquals(steps(listOf(Unknown("U"), Unknown("M"), Upstroke, MutedStroke)), styleOf(text).tracks.single().pattern)
    }

    @Test
    fun `a reader before the strokes keeps their tokens as steps it cannot read`() {
        // A first release read every token it did not know as Unknown and wrote it back as it was: the strokes are single
        // tokens of no whitespace or bar line, which normalizing keeps.
        val older = BackingStyle("A", listOf(BackingTrack(null, "guitar", steps(listOf(Hit(false), Unknown("u"), Unknown("m"), Rest)))))
        val text = ChordProBacking.withStyle("{title: A}", older)
        assertTrue(text.contains("guitar: x u m ."))
        assertEquals(steps(listOf(Hit(false), Upstroke, MutedStroke, Rest)), styleOf(text).tracks.single().pattern)
    }

    @Test
    fun `a fill is a line of its own naming the header of the track it fills in for`() {
        val text = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_fill: kick: x x x x}\n" +
            "{x_campfire_fill: rhythm guitar: x u x u}\n{x_campfire_track: rhythm guitar: x . . .}"
        val (kick, kickFill, guitarFill, guitar) = styleOf(text).tracks
        assertFalse(kick.isFill)
        assertTrue(kickFill.isFill && guitarFill.isFill)
        assertEquals(BackingInstrument.KICK, kickFill.kind)
        assertEquals(BackingInstrument.GUITAR, guitarFill.kind)
        assertTrue(kickFill.fills(kick) && guitarFill.fills(guitar))
        assertFalse(kickFill.fills(guitar) || guitarFill.fills(kick) || kickFill.fills(kickFill))
        assertEquals(text, ChordProBacking.withStyle(text, styleOf(text)))
    }

    @Test
    fun `a fill written for a track is read back as that track’s fill`() {
        val guitar = BackingTrack("rhythm", "guitar", steps(listOf(Hit(false), Rest)))
        val fill = BackingTrack.fillOf(guitar, steps(listOf(Upstroke, MutedStroke)))
        val text = ChordProBacking.withStyle("{title: A}", BackingStyle("A", listOf(guitar, fill)))
        // The fill's directive name is one character shorter, so its steps are padded into the track's column.
        assertTrue(text.contains("{x_campfire_track: rhythm guitar: x .}\n{x_campfire_fill: rhythm guitar:  u m}"))
        val read = styleOf(text).tracks
        assertTrue(read[1].fills(read[0]))
        assertEquals(listOf(guitar, fill), read)
    }

    @Test
    fun `a track whose header ends in fill is an ordinary track of an instrument Campfire does not play`() {
        val text = "{x_campfire_start_of_groove: label=\"A\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_track: kick fill: x x}\n{x_campfire_end_of_groove}"
        val (kick, fill) = styleOf(text).tracks
        assertEquals("kick", fill.name)
        assertEquals("fill", fill.instrument)
        assertFalse(fill.isFill || fill.fills(kick))
        assertNull(fill.kind)
        assertEquals(text, ChordProBacking.withStyle(text, styleOf(text)))
    }

    @Test
    fun `fill lines keep their places among the track lines and their column when the groove is reordered`() {
        val text = listOf(
            "{x_campfire_start_of_groove: label=\"A\"}",
            "{x_campfire_track: kick:  x . x .}",
            "{x_campfire_fill: kick:   x x x x}",
            "{x_campfire_track: snare: . x . x}",
            "{x_campfire_end_of_groove}",
        ).joinToString("\n")
        val style = styleOf(text)
        val reordered = style.copy(tracks = listOf(style.tracks[2], style.tracks[0], style.tracks[1]))
        val written = ChordProBacking.withStyle(text, reordered)
        assertEquals(
            listOf(
                "{x_campfire_start_of_groove: label=\"A\"}",
                "{x_campfire_track: snare: . x . x}",
                "{x_campfire_track: kick:  x . x .}",
                "{x_campfire_fill: kick:   x x x x}",
                "{x_campfire_end_of_groove}",
            ).joinToString("\n"),
            written,
        )
        assertEquals(reordered, styleOf(written))
        val changed = style.copy(tracks = style.tracks.mapIndexed { index, track -> if (index == 1) track.copy(pattern = steps(listOf(Hit(true), Hit(true)))) else track })
        assertEquals(text.replace("{x_campfire_fill: kick:   x x x x}", "{x_campfire_fill: kick:   X X}"), ChordProBacking.withStyle(text, changed))
    }

    @Test
    fun `a fill keeps its header and steps through a meter change`() {
        val text = "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\"}\n{x_campfire_fill: snare: x x x x x x x x}"
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\" time=\"3/4\"}\n{x_campfire_fill: snare: x x x x x x}",
            ChordProBacking.withStyle(text, styleOf(text).refitted(beats = 3, unit = 4)),
        )
    }

    @Test
    fun `swing is read as hundredths of its share and written as the share after the meter`() {
        val text = "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\" swing=\"0.6\" feel=loose}\n{x_campfire_track: hat: x x x x}"
        assertEquals(60, styleOf(text).swing)
        assertEquals(text, ChordProBacking.withStyle(text, styleOf(text)))
        val values = listOf(5 to "0.05", 35 to "0.35", 50 to "0.5", 100 to "1")
        values.forEach { (swing, written) ->
            val swung = ChordProBacking.withStyle(text, styleOf(text).copy(swing = swing))
            assertEquals("{x_campfire_start_of_groove: label=\"A\" time=\"4/4\" swing=\"$written\" feel=loose}\n{x_campfire_track: hat: x x x x}", swung)
            assertEquals(swing, styleOf(swung).swing)
        }
        assertEquals(
            "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\" feel=loose}\n{x_campfire_track: hat: x x x x}",
            ChordProBacking.withStyle(text, styleOf(text).copy(swing = BackingStyle.STRAIGHT)),
        )
    }

    @Test
    fun `a swing that is no share from 0 to 1 is straight and a swing written is kept within one`() {
        listOf("1.5", "-0.2", "lots", "").forEach { value ->
            assertEquals(BackingStyle.STRAIGHT, styleOf("{x_campfire_start_of_groove: label=\"A\" swing=\"$value\"}\n{x_campfire_track: hat: x}").swing)
        }
        assertEquals(67, styleOf("{x_campfire_start_of_groove: label=\"A\" swing=0.666}\n{x_campfire_track: hat: x}").swing)
        assertEquals(BackingStyle.MAX_SWING, BackingStyle("A", emptyList(), swing = 140).normalized().swing)
    }

    @Test
    fun `a reader before swing keeps the attribute as written through a meter change`() {
        // A first release kept every attribute but name and time as written, so a swung style refitted there still swings.
        val text = "{x_campfire_start_of_groove: label=\"A\" time=\"4/4\" swing=\"0.6\"}\n{x_campfire_track: hat: x x x x}"
        val refitted = ChordProBacking.withStyle(text, styleOf(text).refitted(beats = 3, unit = 4))
        assertEquals("{x_campfire_start_of_groove: label=\"A\" time=\"3/4\" swing=\"0.6\"}\n{x_campfire_track: hat: x x x}", refitted)
        assertEquals(60, styleOf(refitted).swing)
    }
}
