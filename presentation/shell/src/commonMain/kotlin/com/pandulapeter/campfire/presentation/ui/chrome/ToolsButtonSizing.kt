/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How [ToolsButtonGroup] sizes its selected button: its [weight] beside the others' 1, and its name's [labelScale]. */
internal data class SelectedToolSizing(val weight: Float, val labelScale: Float)

/**
 * The selected tool's button in a row [rowWidth] wide (the gaps between its buttons left out) beside [others] icon-only
 * ones, its name [labelWidth] wide at full size: as wide as its padding, icon, and name take, never narrower than
 * [MIN_SELECTED_BUTTON_WEIGHT] times the others (so a wide window keeps it so), and never so wide that the others go
 * under [MIN_UNSELECTED_BUTTON_WIDTH]. A name that still does not fit is scaled down, a quarter at most, from that width
 * rather than refitted as the button widens through the morph.
 */
internal fun selectedToolSizing(rowWidth: Dp, others: Int, labelWidth: Dp): SelectedToolSizing {
    if (others <= 0) return SelectedToolSizing(weight = 1f, labelScale = 1f)
    val floor = rowWidth * (MIN_SELECTED_BUTTON_WEIGHT / (MIN_SELECTED_BUTTON_WEIGHT + others))
    val ceiling = rowWidth - MIN_UNSELECTED_BUTTON_WIDTH * others
    val selected = maxOf(floor, SELECTED_BUTTON_CHROME + labelWidth).coerceAtMost(maxOf(ceiling, floor))
    val other = (rowWidth - selected) / others
    val labelRoom = selected - SELECTED_BUTTON_CHROME
    val labelScale = if (labelWidth <= 0.dp) 1f else (labelRoom / labelWidth).coerceIn(MIN_LABEL_SCALE, 1f)
    return SelectedToolSizing(weight = selected / other, labelScale = labelScale)
}

/** How much wider than each of the others the selected button is at least, which a wide window leaves it at. */
internal const val MIN_SELECTED_BUTTON_WEIGHT = 2.5f

/** The side padding of the selected button, whose name needs the room more than Material's 16dp would leave it. */
internal val SELECTED_BUTTON_PADDING = 12.dp

/** The side padding of an unselected button, which lets it narrow to a square ([MIN_UNSELECTED_BUTTON_WIDTH]). */
internal val UNSELECTED_BUTTON_PADDING = 8.dp

/** A tool's icon ([DestinationIcon]). */
private val TOOL_ICON_SIZE = 24.dp

/** The narrowest an unselected button goes for the selected one's name: a square of the button's height. */
internal val MIN_UNSELECTED_BUTTON_WIDTH = UNSELECTED_BUTTON_PADDING * 2 + TOOL_ICON_SIZE

/**
 * The selected button around its name: its padding, its icon, the space between the icon and the name, and a dp for the
 * row's weights, which come out in whole pixels, so that a name measured to the pixel is never left a fraction short.
 */
private val SELECTED_BUTTON_CHROME = SELECTED_BUTTON_PADDING * 2 + TOOL_ICON_SIZE + ToggleButtonDefaults.IconSpacing + 1.dp

/** The smallest a selected name is scaled to before its ellipsis. */
private const val MIN_LABEL_SCALE = 0.75f
