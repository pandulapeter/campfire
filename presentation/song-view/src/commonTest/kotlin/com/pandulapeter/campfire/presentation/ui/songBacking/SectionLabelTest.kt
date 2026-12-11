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

import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SectionLabelTest {

    private val text = listOf(
        "{start_of_intro: Intro}",
        "{start_of_grid}",
        "| G . . . |",
        "{end_of_grid}",
        "{start_of_grid: Riff}",
        "| C . . . |",
        "{end_of_grid}",
        "{end_of_intro}",
    ).joinToString("\n")

    @Test
    fun `the grid’s own label titles the sheet`() {
        assertEquals("Riff", sectionLabelOf(pick(BackingPlace.Grids(listOf(1)))))
    }

    @Test
    fun `an unlabelled grid has no name`() {
        assertNull(sectionLabelOf(pick(BackingPlace.Grids(listOf(0)))))
    }

    private fun pick(place: BackingPlace) = SongGroovePick(
        fileName = "song.cho",
        text = text,
        place = place,
        groove = SongGridGroove(name = null, isOwn = false, style = null, origin = null),
        timeSignature = TimeSignature.COMMON_TIME,
        playback = SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = 0, songFret = 0),
            tempo = EffectiveTempo(bpm = 120, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 120),
        ),
        gridGroove = null,
    )
}
