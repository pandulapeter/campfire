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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import kotlin.math.roundToInt

/**
 * Which of the Visual pane's parts are composed ([WindowedPart]): only those reaching into the stretch of the page around
 * its viewport ([composedStretchOf]), so that a song of thousands of lines holds the memory of a few screens of them; a
 * part away from it is a placeholder of the height it last had, which keeps the page's length, its scrolling, the drag of
 * a section across it, and the jumps to it ([com.pandulapeter.campfire.presentation.ui.chart.PartJumps]) as they were.
 * A part never yet composed is given its lines at the pane's average height a line ([estimatedHeightOf]); the page is
 * held still as it is measured above the viewport ([heldScrollOf]), so that nothing on the screen moves.
 *
 * Its heights are kept by what each part draws, not by its place, so that a part added above the others moves no
 * placeholder's height onto its neighbour. Read only in composition ([stretch]) and in layout.
 */
@Stable
internal class PartWindow(private val scroll: SectionDragScroll, private val defaultPixelsPerLine: Float) {

    /** The stretch of the page whose parts are composed, null before its viewport is laid out. */
    val stretch by derivedStateOf { composedStretchOf(scroll.offset, scroll.viewportHeight) }

    private val heights = HashMap<Any, MeasuredPart>()
    private var measuredPixels = 0L
    private var measuredLines = 0L

    /** The height of the part drawing [key], of [lines] lines: the one it was last measured at, else an estimate. */
    fun heightOf(key: Any, lines: Int): Int = heights[key]?.height ?: estimatedHeightOf(lines)

    /** The height [lines] lines are given before they were ever composed. */
    fun estimatedHeightOf(lines: Int): Int = estimatedHeightOf(
        lines = lines,
        pixelsPerLine = if (measuredLines > 0) measuredPixels.toFloat() / measuredLines else defaultPixelsPerLine,
    )

    /** Keeps [height] as what the part drawing [key], of [lines] lines, measures, for its placeholder and the estimates. */
    fun measured(key: Any, lines: Int, height: Int) {
        val before = heights.put(key, MeasuredPart(lines, height))
        if (before != null) {
            measuredPixels -= before.height
            measuredLines -= before.lines
        }
        measuredPixels += height
        measuredLines += lines
    }

    /** Forgets the heights of what no part draws any more ([keys] being what the parts draw now). */
    fun retain(keys: Set<Any>) {
        val iterator = heights.entries.iterator()
        while (iterator.hasNext()) {
            val (key, part) = iterator.next()
            if (key !in keys) {
                measuredPixels -= part.height
                measuredLines -= part.lines
                iterator.remove()
            }
        }
    }

    /** Where [coordinates] stand in the page's content, in pixels from its top, as [composedStretchOf] counts them. */
    fun contentTopOf(coordinates: LayoutCoordinates) = (coordinates.positionInWindow().y - scroll.viewport.top).roundToInt() + scroll.offset

    /**
     * Keeps the screen still as what has its top at [top] changes from [before] to [after] pixels high, giving how far the
     * page was moved for it. In the same layout pass the page was already moved by [moved], of it [movedWithin] for what
     * stands in this one, whose change of height includes it.
     */
    fun hold(top: Int, before: Int, after: Int, moved: Int = 0, movedWithin: Int = 0): Int {
        val held = heldScrollOf(top = top, before = before, after = after, offset = scroll.offset - moved)
        if (held == 0) return 0
        scroll.holdBy(held - movedWithin)
        return held - movedWithin
    }

    private class MeasuredPart(val lines: Int, val height: Int)
}
