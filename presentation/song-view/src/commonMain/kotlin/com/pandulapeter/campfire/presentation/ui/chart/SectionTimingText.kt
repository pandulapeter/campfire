/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_tempo

/**
 * What a part's head, a grid's or a lyric part's, says of its own tempo and time signature (`{tempo}` and `{time}` lines
 * standing before it) whatever the Backing tracks switch says, as the dock names a tempo: "90 BPM · 3/4"; null where it
 * has neither, playing on in the one before it.
 */
@Composable
internal fun sectionTimingTextOf(timing: GridSectionTiming?): String? {
    if (timing == null) return null
    val tempo = timing.tempo?.takeIf { timing.hasOwnTempo }?.let { stringResource(Res.string.song_details_tempo, it) }
    val time = timing.time?.takeIf { timing.hasOwnTime }
    return listOfNotNull(tempo, time).takeIf { it.isNotEmpty() }?.joinIsolated(" · ")
}
