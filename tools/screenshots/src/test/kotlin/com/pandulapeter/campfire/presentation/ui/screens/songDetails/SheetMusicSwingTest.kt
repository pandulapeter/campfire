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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.abc.api.AbcPerformance
import com.pandulapeter.campfire.abc.api.AbcRenderer
import com.pandulapeter.campfire.abc.api.AbcRendering
import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.abc.api.AbcTablature
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import org.koin.dsl.module
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song turned by column whose tunes, engraved for one column, are as tall as makes two of the page and, engraved for
 * two, as makes one again: the page swings between them until a width is found that rests. None of that is the reader's to
 * see, as the song is first opened or opened again.
 */
@OptIn(ExperimentalTestApi::class)
internal class SheetMusicSwingTest {

    @Test
    fun `a song whose sheet music swings the page between one column and two is only seen at rest`() = runAppTest(
        window = TestWindow(width = 585.dp, height = 568.dp),
        songs = listOf(SONG_FILE),
        fontScale = 1.1f,
        pageTurn = PageTurn.COLUMN,
        platform = ImpersonatedPlatform.WINDOWS,
        extraFakes = listOf(module { single<AbcRenderer> { StavesAsWideAsThePage } }),
    ) {
        val opened = open()
        assertTrue(opened.mapNotNull { it.lineWidth }.distinct().size > 1, "The page never swung, so this proves nothing.")
        val rest = opened.last().lineWidth
        assertEquals(listOf(rest), opened.filter { it.isDrawn }.map { it.lineWidth }.distinct(), "The columns changed in view as the song was opened.")

        pressBack()
        val reopened = open()
        assertEquals(listOf(rest), reopened.mapNotNull { it.lineWidth }.distinct(), "The columns changed as the song was opened again.")
    }

    /** Opens the song from the list, and reads every frame until it has long been at rest. */
    private fun AppTestScope.open(): List<Frame> {
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText(TITLE))
        waitForIdle()
        mainClock.autoAdvance = false
        try {
            // On its title: the middle of a card with tags is one of them.
            onNode(hasText(TITLE) and hasClickAction()).performTouchInput { click(Offset(40f, 16f)) }
            return List(FRAMES) {
                // What is engraved is read on another thread, in real time, which the stopped clock would otherwise outrun.
                Thread.sleep(REAL_MILLIS_PER_FRAME)
                mainClock.advanceTimeByFrame()
                frame()
            }
        } finally {
            mainClock.autoAdvance = true
            waitForIdle()
        }
    }

    private fun AppTestScope.frame(): Frame = runWithoutImplicitWait {
        val line = onAllNodes(hasContentDescription(LINE, substring = true), useUnmergedTree = true).fetchSemanticsNodes().firstOrNull()?.unclippedBounds()
            ?: return@runWithoutImplicitWait Frame(lineWidth = null, isDrawn = false)
        val pixels = onRoot().captureToImage().toPixelMap()
        val area = (line.left.toInt().coerceAtLeast(0) until minOf(line.right.toInt(), pixels.width)).flatMap { x ->
            (line.top.toInt() until minOf(line.bottom.toInt(), pixels.height)).map { y -> pixels[x, y].green }
        }
        Frame(lineWidth = line.width, isDrawn = area.any { abs(it - area.first()) > VISIBLE_CONTRAST })
    }

    /** How wide the column holding [LINE] is, null before it is laid out. */
    private class Frame(val lineWidth: Float?, val isDrawn: Boolean)

    /** Staves as abc2svg sets them: as many bars to each as the page's width holds. */
    private object StavesAsWideAsThePage : AbcRenderer {
        override suspend fun render(tune: String, width: Int, transposition: Int, tablature: AbcTablature?): AbcRendering {
            val bars = tune.count { it == '|' }
            val staves = (bars + width / BAR_WIDTH - 1) / (width / BAR_WIDTH)
            val svg = """<svg xmlns="http://www.w3.org/2000/svg" width="${width}px" height="${STAFF_HEIGHT}px" viewBox="0 0 $width $STAFF_HEIGHT"><path d="M0 40h${width}v2h-${width}z"/></svg>"""
            return AbcRendering.Systems(List(staves) { AbcSystem(svg = svg, height = STAFF_HEIGHT.toFloat()) })
        }

        override suspend fun perform(tune: String, transposition: Int) = AbcPerformance.Failed("Nothing is heard here.")
    }

    private companion object {
        const val SONG_FILE = "campfire_tests-a_swinging_tune.cho"
        const val TITLE = "A Swinging Tune"
        const val LINE = "Alles schl"
        const val BAR_WIDTH = 60
        const val STAFF_HEIGHT = 70
        const val FRAMES = 80
        const val REAL_MILLIS_PER_FRAME = 10L
        const val VISIBLE_CONTRAST = 0.05f
    }
}
