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

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How wide each of the [steps] cells of a bar is when [bars] of them stand in a row in [available] width beside the
 * heads, a bar line between each two: as wide as fits, between [MIN_STEP_WIDTH] (so a bar of eight fits whole on a
 * 360 dp phone at the default text size, the rest of the row scrolling sideways) and [MAX_STEP_WIDTH] (so a wide window keeps them cells rather
 * than bars).
 */
internal fun stepWidthOf(available: Dp, steps: Int, bars: Int): Dp =
    ((available - BAR_LINE_WIDTH * (maxOf(1, bars) - 1)) / maxOf(1, steps * bars)).coerceIn(MIN_STEP_WIDTH, MAX_STEP_WIDTH)

/** How wide a row of [bars] bars of [steps] cells each is, the bar lines between them included. */
internal fun rowWidthOf(steps: Int, bars: Int, stepWidth: Dp): Dp = stepWidth * (steps * bars) + BAR_LINE_WIDTH * (maxOf(1, bars) - 1)

internal val MIN_STEP_WIDTH = 33.dp
internal val MAX_STEP_WIDTH = 56.dp

/** The width of the gap a bar line is drawn in, between two bars of a row. */
internal val BAR_LINE_WIDTH = 8.dp

/** The step grid's margin on either side, the screen's own. */
internal val STEP_GRID_MARGIN = 16.dp

/** The width of a track's pinned head, beside its cells, at the default text size. */
internal val TRACK_HEAD_WIDTH = 64.dp

/** The widest a track's head grows with the text size. */
internal val MAX_TRACK_HEAD_WIDTH = 112.dp

/**
 * The width of a track's pinned head at the text size [fontScale]: [TRACK_HEAD_WIDTH] growing with it, up to
 * [MAX_TRACK_HEAD_WIDTH], so that a name of one word fits whole at a large text size while the cells keep their room.
 */
internal fun trackHeadWidthOf(fontScale: Float): Dp = (TRACK_HEAD_WIDTH * fontScale).coerceIn(TRACK_HEAD_WIDTH, MAX_TRACK_HEAD_WIDTH)

/** The height of a row of cells, a touch target's. */
internal val CELL_HEIGHT = 48.dp

/** The widest a segment of the value strip grows: a drum's three stay at the start edge rather than filling the row. */
internal val STRIP_SEGMENT_MAX_WIDTH = 48.dp
