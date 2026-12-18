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

import kotlin.math.roundToInt

/**
 * How a sheet over the editor's field divides the field's pane: its top [uncoveredHeight] and the [coveredRoom] under the
 * sheet, never negative. The two are measured together: the pane can be resized (the window, the keyboard) while a
 * measurement waits to settle, and the room worked out from the height of one pane and the viewport of another can be less
 * than nothing, which no padding can be.
 */
internal data class UncoveredPane(val uncoveredHeight: Float, val coveredRoom: Float)

/** The [UncoveredPane] of a pane [viewportHeight] tall from [viewportTop], under a sheet from [sheetTop], both on the screen. */
internal fun uncoveredPane(sheetTop: Float, viewportTop: Float, viewportHeight: Int): UncoveredPane {
    val uncoveredHeight = (sheetTop - viewportTop).coerceIn(0f, viewportHeight.toFloat())
    return UncoveredPane(uncoveredHeight = uncoveredHeight, coveredRoom = viewportHeight - uncoveredHeight)
}

/**
 * Where to scroll the editor's field so that the line from [lineTop] to [lineBottom] is inside the top [uncoveredHeight]
 * of the pane, the part a sheet over the field leaves uncovered, or null where the line is there already (a match on the
 * screen does not move the text under the eye that has found it) or where there is no room at all. The line is put
 * [margin] below the top of that part, but never more than a third of it down, since a narrow strip has no room to spare.
 */
internal fun revealTarget(lineTop: Float, lineBottom: Float, scroll: Int, uncoveredHeight: Float, margin: Float): Int? {
    if (uncoveredHeight <= 0f) return null
    if (lineTop >= scroll && lineBottom <= scroll + uncoveredHeight) return null
    val usedMargin = minOf(margin, uncoveredHeight / 3)
    return (lineTop - usedMargin).roundToInt().coerceAtLeast(0)
}

/**
 * Where to scroll the editor's field sideways so that [x], measured from the left edge of the field's [contentWidth],
 * is at least [margin] inside the [viewportWidth] the pane shows of it, or null where it is there already.
 *
 * A sideways scroll counts from the start of its content: from the left in a field laid out from the left, from the
 * right in a right-to-left song's field ([isRightToLeft]), where the content is placed against the pane's right edge and
 * scrolling shows more of its left. So [x] is measured from the start before it is compared, and the target leaves the
 * margin on the side the text grows from.
 */
internal fun horizontalRevealTarget(
    x: Float,
    scroll: Int,
    viewportWidth: Int,
    contentWidth: Int,
    margin: Float,
    isRightToLeft: Boolean,
): Int? {
    val fromStart = if (isRightToLeft) contentWidth - x else x
    if (fromStart >= scroll + margin && fromStart <= scroll + viewportWidth - margin) return null
    return (fromStart - margin).roundToInt().coerceAtLeast(0)
}
