/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Where the editor's Visual pane stands, read as Text takes its place, which opens with the caret on the first line of
 * the part at the pane's top ([topBlock]). Set by the pane's song while it is shown, read outside the snapshot system.
 */
class VisualPagePlace {

    internal var readTopBlock: (() -> Int?)? = null

    /** Whether the song is drawn: not before its text is read, nor for one too long for the pane, which then has no place. */
    val isShown get() = readTopBlock != null

    /**
     * The part at the pane's top, by its index among the draft's blocks (`ChordProSongBlocks.blocksOf`): the last whose
     * top is at or above the pane's; null where the pane is scrolled above every part, or shows none.
     */
    fun topBlock(): Int? = readTopBlock?.invoke()
}

/** The editor's [VisualPagePlace], which the Visual pane's song keeps; null elsewhere. */
val LocalVisualPagePlace = staticCompositionLocalOf<VisualPagePlace?> { null }
