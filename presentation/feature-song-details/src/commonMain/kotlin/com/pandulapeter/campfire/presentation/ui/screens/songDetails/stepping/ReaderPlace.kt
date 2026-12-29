/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

/** Where the reader is in a song, in terms every new layout and viewport of it can answer with a scroll position ([RowSnapFlingBehavior]). */
internal sealed interface ReaderPlace {

    /** At the song's start, where a step on brought them, until they move from it. */
    data object Start : ReaderPlace

    /**
     * At the song's end, its last line in view, where a step back brought them, until they move from it: one of its own for every
     * step, which is asked once whether the song it brought in is seen whole, and so from its [Start].
     */
    class End : ReaderPlace

    /** At the line they came to rest on by a move of their own. */
    data class Line(val anchor: ReadingAnchor) : ReaderPlace
}
