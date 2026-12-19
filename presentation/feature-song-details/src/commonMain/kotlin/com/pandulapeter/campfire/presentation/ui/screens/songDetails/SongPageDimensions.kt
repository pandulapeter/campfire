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

import androidx.compose.ui.unit.dp

internal val PAGE_TOP_PADDING = 2.dp // Inside the scroll, above the first row, and read with it.

/** Added above [PAGE_TOP_PADDING]: under the app bar the first row would sit too close to it. */
internal val PAGE_TOP_PADDING_UNDER_APP_BAR = 3.dp

internal val PAGE_HORIZONTAL_PADDING = 8.dp
internal val STEP_BUTTON_SIZE = 40.dp
internal val STEP_BUTTON_GAP = 8.dp

/**
 * The backing's stop button's, smaller than the step buttons beside it: a control pressed once at a song's end, set apart
 * from the play and pause pressed throughout, and narrow enough to keep the step buttons' column as wide as it is.
 */
internal val BACKING_STOP_SIZE = 32.dp

/**
 * The room the backing's stop button takes a press in, around its [BACKING_STOP_SIZE]: a whole touch target, which also
 * keeps the buttons beside it, pressed throughout a song, a slip of the finger further from the one press that loses the
 * place in it.
 */
internal val BACKING_STOP_TARGET = 48.dp

/** How much room the backing's stop button takes beside the step buttons while it is there: its target's and a gap. */
internal val BACKING_STOP_ROOM = BACKING_STOP_TARGET + STEP_BUTTON_GAP

/** How far the step buttons are from the bottom of the pages, above the setlist's pager bar where there is one. */
internal val STEP_BUTTON_EDGE_MARGIN = 8.dp

/**
 * How much room the row of step buttons takes at the bottom of a song turned by column, under the bottom padding the
 * pages have anyway, so that it never covers a line.
 */
internal val STEP_ROW_HEIGHT = STEP_BUTTON_EDGE_MARGIN + STEP_BUTTON_SIZE
