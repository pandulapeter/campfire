/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SETLIST_CONTROLS_MIN_WIDTH

/**
 * How wide the dock's controls are in one line, before they are laid out: the instrument card ([card], none without one)
 * and the tempo chip ([tempoChip], none without one), each with the gap that parts it from what stands beside it.
 */
internal class DockControlWidths(val card: Dp, val tempoChip: Dp) {

    /** What a row [rowWidth] wide leaves between them, their gaps taken. */
    fun roomBetween(rowWidth: Dp) = rowWidth - (if (card > 0.dp) card + DOCK_ITEM_GAP else 0.dp) - (if (tempoChip > 0.dp) tempoChip + DOCK_ITEM_GAP else 0.dp)
}

/**
 * Whether the scale suggestions share the dock's one row [rowWidth] wide with the controls ([widths]): where a few of
 * them fit between the controls ([FEW_SCALES_ROOM]), the rest a scroll away. Where not even that many fit they get a row
 * of their own rather than scrolling one at a time through a gap (`dockLayoutOf`). Decided without the chips' own width:
 * a song's are wider than that room in nearly every key, and so its dock is the same height whatever scales it has.
 */
internal fun scalesFitBesideControls(widths: DockControlWidths, rowWidth: Dp) = widths.roomBetween(rowWidth) >= FEW_SCALES_ROOM

/** Room for a few scale chips: two of a usual name whole and the start of a third, which says that they scroll. */
internal val FEW_SCALES_ROOM = 320.dp

/**
 * Whether the setlist's pager bar, [rowWidth] wide inside its padding, holds the dock's controls ([widths]) around its
 * own: always the instrument card alone, which is cut short where it must be, and the card and the tempo chip where
 * their names and the setlist's controls all fit ([SETLIST_CONTROLS_MIN_WIDTH]).
 */
internal fun controlsFitPagerBar(widths: DockControlWidths, rowWidth: Dp) =
    widths.tempoChip == 0.dp || widths.roomBetween(rowWidth) >= SETLIST_CONTROLS_MIN_WIDTH

/**
 * Whether the metronome panel, at least [panelMinWidth] wide (`dockMetronomePanelMinWidth`), fits beside the instrument
 * card ([widths]) in the dock's one row [rowWidth] wide: where it does not, the card and the tempo chip stand as the
 * controls' row instead (`dockLayoutOf`), so that play and stop are never squeezed out. Always without a card.
 */
internal fun metronomePanelFitsBesideCard(widths: DockControlWidths, rowWidth: Dp, panelMinWidth: Dp) =
    widths.card == 0.dp || rowWidth - widths.card - DOCK_ITEM_GAP >= panelMinWidth
