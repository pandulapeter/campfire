/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Keeps the line at the top of the field's viewport there when the field's text is laid out in another style: the
 * leading tightens as the keyboard leaves a short window ([fieldTextStyle]'s compact typing) and loosens as it goes, and
 * a scroll kept in pixels would then show text further down or up the song, by a quarter of everything above the top
 * line. Belongs right inside the vertical scroll ([scrollState]), whose content the text starts at the top of, and is
 * measured before the scroll places it, so the scroll is moved in the frame that lays the new style out, never a frame
 * later. The [textLayout] is the field's own, laid out while this measures it.
 */
internal fun Modifier.keepingTopLineThroughRestyle(scrollState: ScrollState, textLayout: TextLayoutHolder) =
    this then TopLineKeepingElement(scrollState = scrollState, textLayout = textLayout)

/**
 * Where to scroll so that the line from [newLineTop] to [newLineBottom] shows as far into it at the top of the viewport
 * as the same line, from [lineTop] to [lineBottom], did at [scroll].
 */
internal fun scrollKeepingLine(scroll: Int, lineTop: Float, lineBottom: Float, newLineTop: Float, newLineBottom: Float): Int {
    val height = lineBottom - lineTop
    val into = if (height > 0f) ((scroll - lineTop) / height).coerceIn(0f, 1f) else 0f
    return (newLineTop + into * (newLineBottom - newLineTop)).roundToInt().coerceAtLeast(0)
}

private data class TopLineKeepingElement(
    private val scrollState: ScrollState,
    private val textLayout: TextLayoutHolder,
) : ModifierNodeElement<TopLineKeepingNode>() {

    override fun create() = TopLineKeepingNode(scrollState = scrollState, textLayout = textLayout)

    override fun update(node: TopLineKeepingNode) {
        node.scrollState = scrollState
        node.textLayout = textLayout
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "keepingTopLineThroughRestyle"
    }
}

private class TopLineKeepingNode(
    var scrollState: ScrollState,
    var textLayout: TextLayoutHolder,
) : Modifier.Node(), LayoutModifierNode {

    private var lastLayout: TextLayoutResult? = null

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        val layout = textLayout.getResult()
        val previous = lastLayout
        lastLayout = layout
        if (layout != null && previous != null && previous.layoutInput.style != layout.layoutInput.style) {
            val scroll = scrollState.value
            val line = previous.getLineForVerticalPosition(scroll.toFloat()).coerceAtMost(layout.lineCount - 1)
            val target = scrollKeepingLine(
                scroll = scroll,
                lineTop = previous.getLineTop(line),
                lineBottom = previous.getLineBottom(line),
                newLineTop = layout.getLineTop(line),
                newLineBottom = layout.getLineBottom(line),
            )
            // Not a suspending scroll: one would be clamped to the maximum of the old height, and land a frame later.
            // A raw delta moves the state at once, before the scroll reads it to place this content.
            scrollState.dispatchRawDelta((target - scroll).toFloat())
        }
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
}
