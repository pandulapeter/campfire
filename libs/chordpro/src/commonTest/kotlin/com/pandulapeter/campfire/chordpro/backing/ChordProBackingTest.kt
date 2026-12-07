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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hit
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Hold
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Note
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Rest
import com.pandulapeter.campfire.chordpro.backing.BackingStep.Sustain
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProBackingTest {

    private val song = """
        {title: Song}
        {x_campfire_backing: Driving rock}

        [G]Words
        {start_of_x_campfire_backing: name="Driving rock"}
        kick:   x . . . x . x .
        # the bass walks
        bass:   R . . R 5 . R .
        rhythm guitar: . . X . . . X . | . . X . X - X .
        pad:    ~
        {end_of_x_campfire_backing}
    """.trimIndent()

    private fun steps(vararg bars: List<BackingStep>) = BackingPattern.Steps(bars.toList())

    private fun track(line: String) = ChordProBacking.stylesIn("{start_of_x_campfire_backing: name=\"A\"}\n$line\n{end_of_x_campfire_backing}").single().tracks.single()

    @Test
    fun `the directive names the style the song plays`() {
        assertEquals("Driving rock", ChordProBacking.styleNameOf(ChordProParser.parse(song).metadata))
        assertNull(ChordProBacking.styleNameOf(ChordProParser.parse("{x_campfire_backing: }").metadata))
    }

    @Test
    fun `an environment is read as a style of a track a line`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        assertEquals(listOf("kick", "bass", "guitar", "pad"), style.tracks.map { it.instrument })
        assertEquals(listOf(null, null, "rhythm", null), style.tracks.map { it.name })
        assertEquals(steps(listOf(Hit(false), Rest, Rest, Rest, Hit(false), Rest, Hit(false), Rest)), style.tracks[0].pattern)
        assertEquals(steps(listOf(Sustain)), style.tracks[3].pattern)
    }

    @Test
    fun `every token is read as its step`() {
        assertEquals(
            steps(
                listOf(
                    Rest, Hit(isAccent = false), Hit(isAccent = true), Note(BackingRole.ROOT), Note(BackingRole.ROOT), Note(BackingRole.THIRD),
                    Note(BackingRole.FIFTH), Note(BackingRole.SEVENTH), Note(BackingRole.OCTAVE), Hold, Sustain,
                ),
            ),
            track("bass: . x X R r 3 5 7 8 - ~").pattern,
        )
    }

    @Test
    fun `a token that cannot be read is a rest`() {
        assertEquals(steps(listOf(Rest, Hit(false), Rest)), track("snare: ? x 9").pattern)
    }

    @Test
    fun `bars are split at a bar line with or without spaces and an empty bar is none`() {
        assertEquals(steps(listOf(Hit(false), Rest), listOf(Rest, Hit(true))), track("hat: | x .|. X | |").pattern)
    }

    @Test
    fun `strum follows the grid’s strum row`() {
        assertEquals(BackingPattern.Strum, track("guitar: Strum").pattern)
    }

    @Test
    fun `an unknown instrument is a muted track that is kept`() {
        val track = track("theremin: x . x .")
        assertNull(track.kind)
        assertEquals(BackingInstrument.HAT, track("Hat: x").kind)
        assertTrue(BackingInstrument.KICK.isDrum && !BackingInstrument.PAD.isDrum)
    }

    @Test
    fun `lines with no header are no tracks and an empty or unclosed environment is still read`() {
        val styles = ChordProBacking.stylesIn("{start_of_x_campfire_backing: Plain}\n: x\nno colon\n{end_of_x_campfire_backing}\n{start_of_x_campfire_backing}\nkick: x")
        assertEquals(listOf("Plain", ""), styles.map { it.name })
        assertEquals(listOf(emptyList(), listOf("kick")), styles.map { style -> style.tracks.map { it.instrument } })
    }

    @Test
    fun `an unchanged style is written back byte for byte`() {
        val crlf = song.replace("\n", "\r\n") + "\r\n"
        listOf(song, crlf).forEach { text ->
            ChordProBacking.stylesIn(text).forEach { assertEquals(text, ChordProBacking.withStyle(text, it)) }
        }
    }

    @Test
    fun `a changed track rewrites its own line only in the column of the others`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val changed = style.copy(tracks = style.tracks.mapIndexed { index, track -> if (index == 1) track.copy(pattern = steps(listOf(Note(BackingRole.ROOT), Hold, Note(BackingRole.FIFTH), Rest))) else track })
        val written = ChordProBacking.withStyle(song, changed)
        assertEquals(song.replace("bass:   R . . R 5 . R .", "bass:   R - 5 ."), written)
        assertEquals(changed, ChordProBacking.styleIn(written, "Driving rock"))
    }

    @Test
    fun `tracks added go after the last and tracks removed leave the other lines`() {
        val style = ChordProBacking.styleIn(song, "Driving rock")!!
        val added = style.copy(tracks = style.tracks + BackingTrack(null, "snare", steps(listOf(Rest, Hit(true)))))
        assertTrue("pad:    ~\nsnare:  . X\n{end_of_x_campfire_backing}" in ChordProBacking.withStyle(song, added))
        val removed = style.copy(tracks = style.tracks.take(1))
        assertEquals(
            "{start_of_x_campfire_backing: name=\"Driving rock\"}\nkick:   x . . . x . x .\n# the bass walks\n{end_of_x_campfire_backing}",
            ChordProBacking.withStyle(song, removed).substringAfter("[G]Words\n"),
        )
    }

    @Test
    fun `a new style is appended as an environment that reads back the same`() {
        val style = BackingStyle(
            name = "Boom \"chuck\"",
            tracks = listOf(BackingTrack(null, "bass", steps(listOf(Note(BackingRole.ROOT), Rest), listOf(Note(BackingRole.FIFTH), Rest))), BackingTrack("lead", "guitar", BackingPattern.Strum)),
        )
        val written = ChordProBacking.withStyle("[G]Words\n", style)
        assertEquals("[G]Words\n\n{start_of_x_campfire_backing: name='Boom \"chuck\"'}\nbass:        R . | 5 .\nlead guitar: strum\n{end_of_x_campfire_backing}\n", written)
        assertEquals(style, ChordProBacking.styleIn(written, style.name))
        assertEquals(listOf("Words"), (ChordProParser.parse(written).blocks.single() as ChordProBlock.Section).lines.map { (it as ChordProLine.Lyrics).text })
    }

    @Test
    fun `the directive is replaced or added after the header or taken out`() {
        assertEquals(song.replace("{x_campfire_backing: Driving rock}", "{x_campfire_backing: waltz}"), ChordProBacking.withStyleName(song, "waltz"))
        assertEquals(song, ChordProBacking.withStyleName(song, "Driving rock"))
        assertEquals("{title: A}\n{x_campfire_backing: waltz}\n[G]Words", ChordProBacking.withStyleName("{title: A}\n[G]Words", "waltz"))
        assertEquals("{title: A}\n[G]Words", ChordProBacking.withStyleName("{title: A}\n{x_campfire_backing: waltz}\n[G]Words", null))
    }
}
