/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.songView.GridBacking

/**
 * The backing the Visual pane's lines are drawn under: only its [GridBacking.heardSung], the chord heard over a sung
 * syllable of the draft [reading] reads at the last [beat] heard (null while nothing plays), as song details finds it.
 * The headings' chips are the song view's alone, so nothing else of it is asked: the pane has its own heads.
 */
internal fun visualGridBackingOf(reading: BackingDraftReading, beat: () -> MetronomeBeat?): GridBacking? {
    // Grooves are not drawn here, so the built-ins need not be read: a name the text does not define stands for one.
    val grids = songGridBackingOf(reading.song, reading.text, builtIns = null) ?: return null
    return GridBacking(
        playStateOf = { BackingPlayState.Stopped },
        heardBars = emptyList(),
        litBar = { null },
        heardBeat = beat,
        heardSung = {
            beat()?.let { heard ->
                heard.accompanimentBar?.let(grids::heardAt)?.let { bar ->
                    grids.sungLines.heardAt(bar, fraction = beatFractionOf(heard.beatIndex, heard.timeSignature.beats))
                }
            }
        },
        progressOf = { _, _ -> null },
        grooveOf = { null },
        isPressedBySpace = { false },
        onPlayStop = {},
        onGrooveSelected = null,
    )
}
