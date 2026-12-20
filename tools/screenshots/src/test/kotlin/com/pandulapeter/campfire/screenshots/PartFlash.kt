/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * For each node of [matchers] (a part's head, standing still while the parts below it grow), whether the window's row of
 * pixels through its middle was tinted over the frames from now, the clock held, against the same row once everything has
 * settled: what a part's arrival flash (`PartJumps`) shows, and nothing else on a still page does.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.flashesSeenAt(vararg matchers: SemanticsMatcher): List<Boolean> {
    val rows = matchers.map { matcher -> onNode(matcher).fetchSemanticsNode().boundsInRoot.center.y.roundToInt() }
    mainClock.autoAdvance = false
    val frames = List(FLASH_FRAMES) {
        mainClock.advanceTimeByFrame()
        val window = runWithoutImplicitWait { captureWindow() }
        rows.map { y -> window.toPixelMap(startX = 0, startY = y, width = window.width, height = 1) }
    }
    mainClock.autoAdvance = true
    mainClock.advanceTimeBy(SETTLE_MILLIS)
    waitForIdle()
    val window = captureWindow()
    return rows.mapIndexed { index, y ->
        val settled = window.toPixelMap(startX = 0, startY = y, width = window.width, height = 1)
        frames.any { it[index].differingCount(settled) > window.width * TINTED_SHARE }
    }
}

/** How many of this row's pixels differ from [other]'s. */
private fun PixelMap.differingCount(other: PixelMap) = (0 until width).count { x ->
    val a = this[x, 0]
    val b = other[x, 0]
    abs(a.red - b.red) > COLOR_TOLERANCE || abs(a.green - b.green) > COLOR_TOLERANCE || abs(a.blue - b.blue) > COLOR_TOLERANCE
}

/** More frames than a flash takes to fade in. */
private const val FLASH_FRAMES = 40
private const val SETTLE_MILLIS = 2_000L
private const val COLOR_TOLERANCE = 0.02f

/** A tint behind a whole part takes a good share of the row even where a wide window's song is a column in its middle. */
private const val TINTED_SHARE = 0.25f
