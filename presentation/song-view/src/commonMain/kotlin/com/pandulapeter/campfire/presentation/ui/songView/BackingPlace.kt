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

import androidx.compose.runtime.Immutable

/**
 * What a heading's backing chips play and pick the style of ([GridBacking]): grids, a lyric section sung over one, or a
 * tab.
 */
@Immutable
sealed interface BackingPlace {

    /** The grids [environments] (one grid's heading, or every lone row of a section, [headedBackingPlace]). */
    @Immutable
    data class Grids(val environments: List<Int>) : BackingPlace

    /**
     * The lyric section whose `{x_campfire_over}` has the ordinal [ordinal] (`SungOver.ordinal`), drawn for its play
     * [occurrence] (`SongHeardBar.occurrence`: the chorus written 0, each recall of it one more), so that only the drawing
     * heard fills and stops; null stands for every play of it (the editor's Visual pane draws a section once).
     */
    @Immutable
    data class Sung(val ordinal: Int, val occurrence: Int? = null) : BackingPlace

    /**
     * The tab [environment] (`PlayableTab.environment`, counted apart from the grids): its label's fold row, or the heading
     * of a section holding it alone. Played at its place in the song (by default), its chip plays the song from
     * there; else it loops the tab alone.
     */
    @Immutable
    data class Tab(val environment: Int) : BackingPlace

    /**
     * The ABC tune written as [text] (`SongGridBacking.tuneWritten`): its section's heading plays the song from it. Named
     * by its text, which the page's run holds, rather than by its count, which only the backing knows.
     */
    @Immutable
    data class Tune(val text: String) : BackingPlace
}
