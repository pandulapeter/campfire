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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.PartJumps
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Keeps what stands at the top of the Visual pane there as the pane's width changes (a phone turned, a window resized, the
 * side panel coming or going), for the song scrolled by [scroll] whose [parts] place themselves with [jumps]: lines wrap
 * into fewer or more rows at another width, so the same scroll in pixels would land parts away, at the song's end where it
 * is near. Scrolled above every part, the page has nothing to keep, and while a line is typed into ([isTyping]) that line is
 * what stays in view (`rememberKeptAboveKeyboard`), which the place at the top could push off the page.
 */
@Composable
internal fun Modifier.placeKeptAcrossWidths(jumps: PartJumps, scroll: SectionDragScroll, parts: SongChartParts, isTyping: () -> Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val currentParts by rememberUpdatedState(parts)
    val currentIsTyping by rememberUpdatedState(isTyping)
    val keeper = remember(jumps, scroll, scope) { PlaceKeeper(jumps, scroll, scope, isTyping = { currentIsTyping() }) { currentParts.parts.flatMap(::targetsOf) } }
    return layout { measurable, constraints ->
        // Told before the parts are measured at the new width, while each still answers where it stood at the old one.
        keeper.onWidth(constraints.maxWidth)
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}

/** The places on the page the part [part] has: a lyric part's, or each of its grids'. */
private fun targetsOf(part: SongPart): List<PartJump> = when (part) {
    is SongPart.Lyrics -> listOf(PartJump.Lyrics(part.block))
    is SongPart.Grids -> part.sections.map(PartJump::Grid)
}

private class PlaceKeeper(
    private val jumps: PartJumps,
    private val scroll: SectionDragScroll,
    private val scope: CoroutineScope,
    private val isTyping: () -> Boolean,
    private val targets: () -> List<PartJump>,
) {
    private var width: Int? = null
    private var changes = 0
    private var keeping: Job? = null

    fun onWidth(width: Int) {
        val previous = this.width
        this.width = width
        if (previous == null || previous == width) return
        changes++
        // A width changing over many frames (the panel gliding in, a window dragged) goes on keeping the place it started at.
        if (keeping?.isActive == true) return
        val place = placeAtTop() ?: return
        keeping = scope.launch { keep(place) }
    }

    private fun placeAtTop(): Place? {
        val part = jumps.partAtTop() ?: return null
        val top = jumps.topOf(part) ?: return null
        val passed = scroll.viewport.top - top
        val next = targets().mapNotNull { target -> jumps.topOf(target)?.takeIf { it > top }?.let { target to it } }.minByOrNull { (_, nextTop) -> nextTop }
        return Place(part = part, passed = passed, next = next?.first, share = next?.let { (_, nextTop) -> passed / (nextTop - top) } ?: 0f)
    }

    /**
     * Scrolls the page to [place] each frame until the width has held for [SETTLED_MILLIS], which is how long the page takes
     * to grow into its new height. A finger on the page ends it, its scroll refusing this one; a scroll of the page's own
     * gives way to it, as the one bringing the focused field back into a window grown shorter, which is still running as
     * the typing ends with the turn.
     */
    private suspend fun keep(place: Place) {
        var seen = changes
        var since = withFrameNanos { it }
        var now = since
        while (now - since < SETTLED_MILLIS * NANOS_PER_MILLI) {
            if (!isTyping()) topOf(place)?.let { top -> (top - scroll.viewport.top).let { if (abs(it) >= 1f) scroll.scrollBy(it) } }
            now = withFrameNanos { it }
            if (seen != changes) {
                seen = changes
                since = now
            }
        }
    }

    /** Where in the window what stood at the pane's top now stands. */
    private fun topOf(place: Place): Float? {
        val top = jumps.topOf(place.part) ?: return null
        val nextTop = place.next?.let(jumps::topOf) ?: return top + place.passed
        return top + (nextTop - top) * place.share
    }
}

/**
 * What stood at the pane's top: [passed] pixels into the part [part], which is the [share] of the way to the part after it
 * ([next], null for the last one).
 */
private class Place(val part: PartJump, val passed: Float, val next: PartJump?, val share: Float)

private const val SETTLED_MILLIS = 700L
private const val NANOS_PER_MILLI = 1_000_000L
