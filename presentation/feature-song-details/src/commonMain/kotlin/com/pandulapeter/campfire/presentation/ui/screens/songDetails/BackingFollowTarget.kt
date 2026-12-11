/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.ReadingWindow
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows

/**
 * Where a page following its backing ([BackingFollowEffect]) moves a scroll at [scroll], [viewport] long and at most
 * [maxValue], so that the [played] piece (the grid line heard, in [rows]' coordinates) is read; null where it is read
 * there already, so that nothing moves while the line is in view.
 *
 * In pages, the line is read once it is whole on the screen less what [window] covers, and the page turns to the stop
 * holding it ([SongRows.stepOffsets]: a row, a section, or a strip's column) as a pedal would, or, in a stop taller than
 * the screen, to the line itself under the top edge's fade. A strip turned by column ([SongRows.isAcross]) moves on the
 * moment the backing leaves a column, though the next is in view already: the column played (dimmed now) leaves, and the
 * one heard becomes the first on the screen, so the columns after it come into view while it plays. In one column ([isContinuous]), a line is read anywhere from
 * under the top edge's fade down to three quarters of the screen, and is brought a third of the way down: the eye reads
 * ahead of the line played, and the song moves in calm steps a few lines apart, not a little at every bar.
 */
internal fun backingFollowTargetOf(
    played: SongPiece,
    scroll: Int,
    viewport: Int,
    maxValue: Int,
    rows: SongRows,
    window: ReadingWindow,
    isContinuous: Boolean,
): Int? {
    if (viewport <= 0) return null
    val target = if (isContinuous) {
        val isRead = played.start >= scroll + window.top && played.end <= scroll + viewport * READ_UNTIL_QUARTERS / 4
        if (isRead) return null
        played.start - viewport / 3
    } else if (rows.isAcross) {
        val stop = rows.stepOffsets.lastOrNull { it <= played.start }?.coerceAtLeast(0) ?: 0
        // The strip's end clamps its last stops, so a column already in view there is never turned back to.
        if (stop < scroll && played.start >= scroll) return null
        stop
    } else {
        val top = scroll + minOf(window.top, rows.scrolledIntoRow(scroll).coerceAtLeast(0))
        val readable = viewport - window.bottom - window.sides
        if (played.start >= top && played.end <= scroll + readable) return null
        val stop = rows.stepOffsets.lastOrNull { it <= played.start }?.coerceAtLeast(0) ?: 0
        if (played.end <= stop + readable) stop else played.start - window.top
    }
    return target.coerceIn(0, maxValue.coerceAtLeast(0)).takeIf { it != scroll }
}

private const val READ_UNTIL_QUARTERS = 3
