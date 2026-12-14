/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The side a song's title ends at on its card, in an interface of the other direction, told by its closing period, which
 * is all there is at that side but for the foot of a line. Read from the picture: the layout a text reports to a test is laid
 * out again without the interface's direction.
 */
@OptIn(ExperimentalTestApi::class)
internal class NameDirectionTest {

    @Test
    fun `an English title ends at its right in Hebrew`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        libraryFiles = mapOf("songs/hum.cho" to "{title: HHH.}\n{artist: Campfire Tests}\nHum".encodeToByteArray()),
    ) {
        val (left, right) = inkAtSidesOf("HHH.")
        assertTrue(right < left / 2, "The ink is $left tall at the left and $right at the right.")
    }

    @Test
    fun `a Hebrew title ends at its left in English`() = runAppTest(
        libraryFiles = mapOf("songs/hum.cho" to "{title: ההה.}\n{artist: Campfire Tests}\nהה".encodeToByteArray()),
    ) {
        val (left, right) = inkAtSidesOf("ההה.")
        assertTrue(left < right / 2, "The ink is $left tall at the left and $right at the right.")
    }

    @Test
    fun `an English title too long for a song’s bar is cut at its right in Hebrew`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        libraryFiles = mapOf("songs/hum.cho" to "{title: $LONG_TITLE}\n{artist: Campfire Tests}\nHum".encodeToByteArray()),
    ) {
        tap(hasText(LONG_TITLE) and hasClickAction())
        waitForIdle()
        val (left, right) = inkAtSidesOf(LONG_TITLE)
        assertTrue(right < left / 2, "The ink is $left tall at the left and $right at the right.")
    }

    /** How many rows have ink in the two outermost columns of the title at either side. */
    private fun AppTestScope.inkAtSidesOf(title: String): Pair<Int, Int> {
        val pixels = onNode(hasText(title), useUnmergedTree = true).captureToImage().toPixelMap()
        val inked = (0 until pixels.width).filter { x -> pixels.inkInColumn(x).isNotEmpty() }
        fun rows(columns: List<Int>) = columns.flatMap { pixels.inkInColumn(it) }.distinct().size
        return rows(inked.take(2)) to rows(inked.takeLast(2))
    }

    private fun PixelMap.inkInColumn(x: Int): List<Int> {
        val background = this[0, 0].luminance()
        return (0 until height).filter { y -> abs(this[x, y].luminance() - background) > 0.2f }
    }

    private companion object {
        val LONG_TITLE = "H".repeat(40)
    }
}
