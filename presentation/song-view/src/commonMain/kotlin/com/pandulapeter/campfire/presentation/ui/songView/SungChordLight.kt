/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * The light on the chord of the lyric line [sung] that the song's backing plays under it ([GridBacking.heardSung]): a
 * line of a section sung over a grid has its chords lit as a grid's bars are, the index of the chord among the line's
 * standing for the bar's, which the page follows ([BackingFollower.sungChordOf]). A recalled
 * chorus lights only where the play heard is drawn ([LocalSectionPlays]). Null where the line is sung over nothing, or
 * nothing plays this song's grids.
 */
@Composable
internal fun rememberSungChordLight(sung: SungLine?): GridBarLight<Int>? {
    val plays = LocalSectionPlays.current
    if (plays == null || sung == null) return null
    return remember(plays, sung) { plays.sungChordLight(sung) }
}
