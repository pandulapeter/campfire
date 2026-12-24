/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle
import com.pandulapeter.campfire.presentation.ui.backing.SongStyle
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlin.test.Test
import kotlin.test.assertEquals

class SongStyleRowsTest {

    private val folk = BackingStyle(name = "Folk", tracks = emptyList())
    private val builtIns = listOf("folk" to folk)
    private val text = listOf(
        "{x_campfire_style: Kick}",
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: label=\"Verse\"}", "{x_campfire_style: folk}",
        "| C . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `a section playing a built in the song names by id marks that row and offers the song’s style to edit`() {
        val rows = songStyleRowsOf(pick(SongGridStyle(name = "Folk", isOwn = true, style = folk, origin = StyleOrigin.BuiltIn("folk"))), builtIns, AUTOMATIC)
        assertEquals(listOf(SongStyle(name = "folk", title = "Folk"), SongStyle(name = "Pad", title = "Pad")), rows.styles)
        assertEquals("folk", rows.played)
        assertEquals(false, rows.isDefaultPlayed)
        assertEquals("Kick", rows.defaultDescription)
        assertEquals("Kick", rows.defaultEdited)
    }

    @Test
    fun `a section playing the automatic style marks the song’s style and offers nothing to edit there`() {
        val rows = songStyleRowsOf(pick(SongGridStyle(name = null, isOwn = false, style = null, origin = null)), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals(null, rows.played)
        assertEquals(AUTOMATIC, rows.defaultDescription)
        assertEquals(null, rows.defaultEdited)
    }

    @Test
    fun `a lyric section’s first row describes and edits its grid’s own style`() {
        val grid = SongGridStyle(name = "Folk", isOwn = true, style = folk, origin = StyleOrigin.BuiltIn("folk"))
        val rows = songStyleRowsOf(
            pick(SongGridStyle(name = "Pad", isOwn = true, style = null, origin = null), place = BackingPlace.Sung(0), gridStyle = grid),
            builtIns,
            AUTOMATIC,
        )
        assertEquals("Pad", rows.played)
        assertEquals("Folk", rows.defaultDescription)
        assertEquals("Folk", rows.defaultEdited)
    }

    @Test
    fun `a lyric section over a grid playing the song’s style describes the song’s`() {
        val grid = SongGridStyle(name = "Kick", isOwn = false, style = null, origin = null)
        val rows = songStyleRowsOf(pick(grid.copy(), place = BackingPlace.Sung(0), gridStyle = grid), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals("Kick", rows.defaultDescription)
        assertEquals("Kick", rows.defaultEdited)
    }

    @Test
    fun `a tab naming no style describes and edits the song’s as a grid does`() {
        val rows = songStyleRowsOf(pick(SongGridStyle(name = "Kick", isOwn = false, style = null, origin = null), place = BackingPlace.Tabs(listOf(0))), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals("Kick", rows.defaultDescription)
        assertEquals("Kick", rows.defaultEdited)
    }

    @Test
    fun `a song on the automatic style offers the styles it holds to become its own with a built-in by its name`() {
        val automatic = text.replace("{x_campfire_style: Kick}\n", "")
        val rows = songStyleRowsOf(pick(SongGridStyle(name = "Folk", isOwn = true, style = folk, origin = StyleOrigin.BuiltIn("folk")), text = automatic), builtIns, AUTOMATIC)
        assertEquals(
            listOf(SongStyle(name = "folk", title = "Folk"), SongStyle(name = "Kick", title = "Kick"), SongStyle(name = "Pad", title = "Pad")),
            rows.songChoices,
        )
    }

    @Test
    fun `a song with a style of its own offers its other styles to become it`() {
        val rows = songStyleRowsOf(pick(SongGridStyle(name = null, isOwn = false, style = null, origin = null)), builtIns, AUTOMATIC)
        assertEquals(listOf("Folk", "Pad"), rows.songChoices.map { it.title })
    }

    @Test
    fun `a section naming the song’s style by itself is marked on the song’s row`() {
        val rows = songStyleRowsOf(pick(SongGridStyle(name = "Kick", isOwn = true, style = null, origin = null)), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals(false, rows.styles.any { it.name == rows.played })
    }

    @Test
    fun `a section whose bars play a style of their own offers no other to the song`() {
        val grid = SongGridStyle(name = "Pad", isOwn = true, style = null, origin = null)
        val rows = songStyleRowsOf(pick(grid.copy(isOwn = false), place = BackingPlace.Sung(0), gridStyle = grid), builtIns, AUTOMATIC)
        assertEquals(emptyList(), rows.songChoices)
    }

    @Test
    fun `a lyric section over bars of a style of their own lists the song’s style too and marks it where it plays it`() {
        val grid = SongGridStyle(name = "Pad", isOwn = true, style = null, origin = null)
        val rows = songStyleRowsOf(pick(SongGridStyle(name = "Kick", isOwn = true, style = null, origin = null), place = BackingPlace.Sung(0), gridStyle = grid), builtIns, AUTOMATIC)
        assertEquals(listOf("Folk", "Kick", "Pad"), rows.styles.map { it.title })
        assertEquals("Kick", rows.played)
        assertEquals(false, rows.isDefaultPlayed)
    }

    @Test
    fun `a section in another meter than the song’s style names that style as the one it cannot play`() {
        val automatic = SongGridStyle(name = null, isOwn = false, style = null, origin = null)
        assertEquals("Kick", songStyleRowsOf(pick(automatic).copy(timeSignature = TimeSignature(3, 4)), builtIns, AUTOMATIC).unfitDefault)
        assertEquals(null, songStyleRowsOf(pick(automatic), builtIns, AUTOMATIC).unfitDefault)
    }

    private fun pick(style: SongGridStyle, place: BackingPlace = BackingPlace.Grids(listOf(0)), gridStyle: SongGridStyle? = null, text: String = this.text) = SongStylePick(
        fileName = "song.cho",
        text = text,
        place = place,
        style = style,
        timeSignature = TimeSignature.COMMON_TIME,
        playback = SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = 0, songFret = 0),
            tempo = EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 120),
        ),
        gridStyle = gridStyle,
    )

    private companion object {
        const val AUTOMATIC = "Automatic"
    }
}
