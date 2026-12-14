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

import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine

/** What a note's sheet of the Visual pane is open on: a comment the song holds, or a new one after a line. */
internal sealed interface OpenedNote {

    /** The comment [comment], its words changed or it taken out. */
    data class Written(val comment: SongBlockContent.Comment) : OpenedNote

    /** A new comment after the line at [after] (its block, and its place among the block's lines). */
    data class New(val after: PendingLine) : OpenedNote

    /** A new comment on a line of its own after the part at [after] (null: before the first, after the header). */
    data class AfterPart(val after: Int?) : OpenedNote
}
