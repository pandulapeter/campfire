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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.jumpTarget

/**
 * The [part] at [index] among the song's, composed ([content]) only while it reaches into the [window]'s stretch, while
 * it holds the focus (a line typed into or selected, so a keyboard keeps its word as the part scrolls away and back), while
 * something is typed into it, or while [isHeard] (so the backing follow finds what plays wherever it is). Else it is a
 * placeholder as high as the part last was, where its jumps still land.
 */
@Composable
internal fun WindowedPart(
    part: VisualPart,
    index: Int,
    window: PartWindow,
    isHeard: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val key = remember(part) { part.windowKey() }
    val lines = part.songBlock.lastLine - part.songBlock.leadLine + 1
    val placed = remember { PlacedSlot() }
    val currentIsHeard by rememberUpdatedState(isHeard)
    val isTyped = part.typed != null
    val currentIsTyped by rememberUpdatedState(isTyped)
    val currentKey by rememberUpdatedState(key)
    val isComposed by remember(window, index) {
        derivedStateOf {
            placed.hasFocus || currentIsTyped || currentIsHeard() || window.stretch.let { stretch ->
                val top = placed.top
                when {
                    stretch == null -> index < OPENING_PARTS
                    top == null -> isInStretch(index * window.heightOf(currentKey, lines), window.heightOf(currentKey, lines), stretch)
                    else -> isInStretch(top, placed.height, stretch)
                }
            }
        }
    }
    // A column, as the section's own place is: a part emits its gap, its lead, its head, and its lines one under another.
    Column(
        modifier = Modifier
            .onFocusChanged { placed.hasFocus = it.hasFocus }
            .onPlaced { placed.top = window.contentTopOf(it) }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val before = placed.height
                placed.top?.let { top -> if (before > 0 && before != placeable.height) window.hold(top = top, before = before, after = placeable.height) }
                placed.height = placeable.height
                if (placed.isComposed) window.measured(currentKey, lines, placeable.height)
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            },
    ) {
        placed.isComposed = isComposed
        if (isComposed) {
            content()
        } else {
            PartPlaceholder(part = part, height = window.heightOf(key, lines))
        }
    }
}

/** What the [PartWindow] keeps a part's height by: what it draws, wherever it stands and whatever is typed into it. */
internal fun VisualPart.windowKey(): Any = copy(block = 0, typed = null)

/** A part away from the screen: its height, and where a jump to it ([PartJump]) lands until it is composed. */
@Composable
private fun PartPlaceholder(part: VisualPart, height: Int) {
    val targets = remember(part.block, part.kind) {
        when (val kind = part.kind) {
            is VisualPartKind.Grids -> kind.sections.map { (section, _) -> PartJump.Grid(section) }
            is VisualPartKind.Lyrics -> listOf(PartJump.Lyrics(part.block))
        }
    }
    var modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { height.toDp() })
    targets.forEach { modifier = modifier.jumpTarget(it) }
    Spacer(modifier = modifier)
}

/**
 * Where a [WindowedPart] was last placed, in pixels of the page's content ([top], null before it ever was) and how high
 * ([height]), whether its content was composed then, and whether it holds the focus.
 */
@Stable
private class PlacedSlot {
    var top by mutableStateOf<Int?>(null)
    var height by mutableIntStateOf(0)
    var hasFocus by mutableStateOf(false)
    var isComposed = false
}

/** How many parts are composed before the page's viewport is laid out, enough to fill a tall window. */
private const val OPENING_PARTS = 8
