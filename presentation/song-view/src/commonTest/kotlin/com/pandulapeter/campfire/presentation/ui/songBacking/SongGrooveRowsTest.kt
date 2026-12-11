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
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.SongGroove
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlin.test.Test
import kotlin.test.assertEquals

class SongGrooveRowsTest {

    private val folk = BackingStyle(name = "Folk", tracks = emptyList())
    private val builtIns = listOf("folk" to folk)
    private val text = listOf(
        "{x_campfire_groove: Kick}",
        "{x_campfire_start_of_groove: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: label=\"Verse\"}", "{x_campfire_groove: folk}",
        "| C . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `a section playing a built in the song names by id marks that row and offers the song’s groove to edit`() {
        val rows = songGrooveRowsOf(pick(SongGridGroove(name = "Folk", isOwn = true, style = folk, origin = GrooveOrigin.BuiltIn("folk"))), builtIns, AUTOMATIC)
        assertEquals(listOf(SongGroove(name = "folk", title = "Folk"), SongGroove(name = "Pad", title = "Pad")), rows.grooves)
        assertEquals("folk", rows.played)
        assertEquals(false, rows.isDefaultPlayed)
        assertEquals("Kick", rows.defaultDescription)
        assertEquals("Kick", rows.defaultEdited)
    }

    @Test
    fun `a section playing the automatic style marks the song’s groove and offers nothing to edit there`() {
        val rows = songGrooveRowsOf(pick(SongGridGroove(name = null, isOwn = false, style = null, origin = null)), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals(null, rows.played)
        assertEquals(AUTOMATIC, rows.defaultDescription)
        assertEquals(null, rows.defaultEdited)
    }

    @Test
    fun `a lyric section’s first row describes and edits its grid’s own groove`() {
        val grid = SongGridGroove(name = "Folk", isOwn = true, style = folk, origin = GrooveOrigin.BuiltIn("folk"))
        val rows = songGrooveRowsOf(
            pick(SongGridGroove(name = "Pad", isOwn = true, style = null, origin = null), place = BackingPlace.Sung(0), gridGroove = grid),
            builtIns,
            AUTOMATIC,
        )
        assertEquals("Pad", rows.played)
        assertEquals("Folk", rows.defaultDescription)
        assertEquals("Folk", rows.defaultEdited)
    }

    @Test
    fun `a lyric section over a grid playing the song’s groove describes the song’s`() {
        val grid = SongGridGroove(name = "Kick", isOwn = false, style = null, origin = null)
        val rows = songGrooveRowsOf(pick(grid.copy(), place = BackingPlace.Sung(0), gridGroove = grid), builtIns, AUTOMATIC)
        assertEquals(true, rows.isDefaultPlayed)
        assertEquals("Kick", rows.defaultDescription)
        assertEquals("Kick", rows.defaultEdited)
    }

    @Test
    fun `a song on the automatic style offers the grooves it holds to become its own with a built-in by its name`() {
        val automatic = text.replace("{x_campfire_groove: Kick}\n", "")
        val rows = songGrooveRowsOf(pick(SongGridGroove(name = "Folk", isOwn = true, style = folk, origin = GrooveOrigin.BuiltIn("folk")), text = automatic), builtIns, AUTOMATIC)
        assertEquals(
            listOf(SongGroove(name = "folk", title = "Folk"), SongGroove(name = "Kick", title = "Kick"), SongGroove(name = "Pad", title = "Pad")),
            rows.songChoices,
        )
    }

    @Test
    fun `a song with a groove of its own offers none to become it`() {
        val rows = songGrooveRowsOf(pick(SongGridGroove(name = null, isOwn = false, style = null, origin = null)), builtIns, AUTOMATIC)
        assertEquals(null, rows.songChoices)
    }

    private fun pick(groove: SongGridGroove, place: BackingPlace = BackingPlace.Grids(listOf(0)), gridGroove: SongGridGroove? = null, text: String = this.text) = SongGroovePick(
        fileName = "song.cho",
        text = text,
        place = place,
        groove = groove,
        timeSignature = TimeSignature.COMMON_TIME,
        playback = SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = 0, songFret = 0),
            tempo = EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 120),
        ),
        gridGroove = gridGroove,
    )

    private companion object {
        const val AUTOMATIC = "Automatic"
    }
}
