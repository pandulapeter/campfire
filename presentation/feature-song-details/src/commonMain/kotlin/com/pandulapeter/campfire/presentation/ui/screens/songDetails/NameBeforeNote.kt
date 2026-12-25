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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.sp

/**
 * A [name] on one line, the [separator] after it, and a [note] that is always whole where it can be: the name is cut
 * short for it, and left out with its separator once a letter or two is all it would keep ([hasRoomForName]), which a
 * note led by a lone dot otherwise ends up beside at a large text size.
 *
 * @param note Told whether the name is left out, for it to say the name too: what is not placed is not there for a screen
 *   reader. To be asked in a semantics block alone, since it is known only once the note is laid out.
 */
@Composable
internal fun NameBeforeNote(
    modifier: Modifier = Modifier,
    name: @Composable () -> Unit,
    separator: @Composable () -> Unit,
    note: @Composable (isNameLeftOut: () -> Boolean) -> Unit,
) {
    var isNameLeftOut by remember { mutableStateOf(false) }
    Layout(
        modifier = modifier,
        contents = listOf<@Composable () -> Unit>(name, separator, { note { isNameLeftOut } }),
    ) { (names, separators, notes), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val note = notes.map { it.measure(loose) }
        val separator = separators.map { it.measure(loose) }
        val room = if (constraints.hasBoundedWidth) (constraints.maxWidth - note.width() - separator.width()).coerceAtLeast(0) else Constraints.Infinity
        // Asked before the name is measured: an intrinsic size asked after it marks the name to be measured once more.
        val isNameShown = hasRoomForName(
            room = room,
            nameWidth = names.maxOfOrNull { it.maxIntrinsicWidth(loose.maxHeight) } ?: 0,
            minWidth = NAME_MIN_WIDTH.roundToPx(),
            noteWidth = note.width(),
        )
        val name = names.map { it.measure(loose.copy(maxWidth = room)) }
        // The name keeps its part of the height while it is left out, so that the bar never changes its own with it.
        val placed = if (isNameShown) listOf(name, separator, note) else listOf(note)
        val width = constraints.constrainWidth(placed.sumOf { it.width() })
        val height = constraints.constrainHeight((name + separator + note).maxOfOrNull { it.height } ?: 0)
        layout(width, height) {
            // Here rather than while measuring, which also runs for an intrinsic size, with other room.
            isNameLeftOut = !isNameShown
            var x = 0
            placed.forEach { part ->
                part.forEach { it.placeRelative(x, (height - it.height) / 2) }
                x += part.width()
            }
        }
    }
}

private fun List<Placeable>.width() = maxOfOrNull { it.width } ?: 0

/**
 * Whether a name [nameWidth] wide is worth drawing in [room]: whole, or cut short with at least [minWidth] of it left. With no
 * note ([noteWidth] 0) it always is, since leaving it out would make room for nothing, and nothing would say it instead.
 */
internal fun hasRoomForName(room: Int, nameWidth: Int, minWidth: Int, noteWidth: Int) = noteWidth == 0 || nameWidth <= room || room >= minWidth

/** About three letters and the ellipsis after them. */
private val NAME_MIN_WIDTH = 36.sp
