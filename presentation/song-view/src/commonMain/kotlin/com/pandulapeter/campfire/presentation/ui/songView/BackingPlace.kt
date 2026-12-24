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
 * What a heading's backing chips play and pick the style of ([GridBacking]): grids, a lyric section sung over one, or
 * tabs.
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
     * The tabs [environments] (`PlayableTab.environment`, counted apart from the grids), in the song's order: one tab's
     * fold row, or the heading of a section holding nothing but tabs (a page writes each system of an intro as a tab of
     * its own), which plays as one part. Its chip plays the song from the first of them played at its place (as a tab is
     * by default); where none is, it loops the first alone.
     */
    @Immutable
    data class Tabs(val environments: List<Int>) : BackingPlace

    /**
     * The ABC tune written as [text] (`SongGridBacking.tuneWritten`): its section's heading plays the song from it. Named
     * by its text, which the page's run holds, rather than by its count, which only the backing knows.
     */
    @Immutable
    data class Tune(val text: String) : BackingPlace
}
