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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.songs_random_picks
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The search opening and closing over the top of a list sorted by artist, which takes the random picks and the headers
 * away and brings them back: the cards that come on screen from below or are pushed off it travel together, and none may
 * be drawn over another on the way.
 */
@OptIn(ExperimentalTestApi::class)
internal class SearchTransitionOverlapTest {

    @Test
    fun `the cards the search brings on screen or pushes off it never run into each other`() = runAppTest(
        // A window the open search's cards run past the bottom of, by less than a row more than the list moves.
        window = TestWindow(width = 741.dp, height = 620.dp),
        platform = ImpersonatedPlatform.MACOS,
        libraryFiles = LIBRARY,
        extraPreferences = mapOf("isRandomPicksQuestionAnswered" to JsonPrimitive(true)),
    ) {
        // The search closes back onto the top only over the list it opened on, so the library and its picks are let settle.
        waitUntil { onAllNodes(hasText(string(Res.string.songs_random_picks))).fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        val search = hasContentDescription(string(Res.string.songs_search)) and hasClickAction()
        val close = hasContentDescription(string(Res.string.close)) and hasClickAction()
        clickWithMouse(search)
        val card = onNode(hasClickAction() and hasText(MEASURED_TITLE)).fetchSemanticsNode().boundsInRoot
        // Inside the card's start padding, where nothing of its content is drawn: a column of the card's own color, broken
        // only by the room between one card and the next.
        val x = (card.left + CARD_EDGE_INSET).roundToInt()
        val cardColor = captureWindow().colorAt(x, card.center.y.roundToInt())
        val longestCard = card.height + HEIGHT_TOLERANCE
        clickWithMouse(close)
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        listOf("opening" to search, "closing" to close).forEach { (change, button) ->
            mainClock.autoAdvance = false
            clickWithMouse(button)
            repeat(TRANSITION_FRAMES) { frame ->
                mainClock.advanceTimeByFrame()
                // The transition never lets the grid idle while the clock is held, so the frame is taken as drawn.
                val run = runWithoutImplicitWait { onRoot().captureToImage() }.longestRunOf(cardColor, x)
                assertTrue(run <= longestCard, "Two cards were drawn over each other on frame $frame of the search $change: one block of card $run px tall.")
            }
            mainClock.autoAdvance = true
            waitForIdle()
            mainClock.advanceTimeBy(SETTLE_MILLIS)
        }
    }

    private fun AppTestScope.clickWithMouse(matcher: SemanticsMatcher) {
        // A mouse rather than a finger, as on the desktop: a touch makes the cards' controls the larger touch targets.
        onNode(matcher).performMouseInput { click() }
        waitForIdle()
    }

    private fun ImageBitmap.colorAt(x: Int, y: Int) = toPixelMap(startX = x, startY = y, width = 1, height = 1)[0, 0]

    /** The tallest unbroken stretch of [color] down the column at [x]. */
    private fun ImageBitmap.longestRunOf(color: Color, x: Int): Int {
        val column = toPixelMap(startX = x, startY = 0, width = 1, height = height)
        var longest = 0
        var current = 0
        for (y in 0 until height) {
            current = if (column[0, y].isCloseTo(color)) current + 1 else 0
            longest = maxOf(longest, current)
        }
        return longest
    }

    private fun Color.isCloseTo(other: Color) =
        abs(red - other.red) < COLOR_TOLERANCE && abs(green - other.green) < COLOR_TOLERANCE && abs(blue - other.blue) < COLOR_TOLERANCE

    private companion object {
        const val MEASURED_TITLE = "Felicia"
        const val SETTLE_MILLIS = 2_000L
        const val CARD_EDGE_INSET = 4f
        const val HEIGHT_TOLERANCE = 2f
        const val COLOR_TOLERANCE = 0.01f
        const val TRANSITION_FRAMES = 40

        /**
         * Over 20 songs, so that the random picks are drawn, filed by artist the way a library tends to be: two artists
         * of one song each first, whose cards an open search puts side by side, and the songs of the ones after them,
         * which the opening search brings up from below the window and the closing one pushes back off it.
         */
        val LIBRARY = listOf(
            "100 Folk Celsius" to "Ohio",
            "4 Non Blondes" to "What's Up",
            "A Csajod" to MEASURED_TITLE,
            "A Csajod" to "Ide tartozom",
            "A Csajod" to "Román lány",
            "ABBA" to "Gimme! Gimme! Gimme!",
            "ABBA" to "Mamma Mia",
            "ABBA" to "The Winner Takes It All",
            "AC/DC" to "Back in Black",
            "AC/DC" to "Dirty Deeds Done Dirt Cheap",
            "AC/DC" to "Highway to Hell",
            "AC/DC" to "Whole Lotta Rosie",
            "Andra" to "Constantine, Constantine",
            "Bon Jovi" to "Always",
            "Bon Jovi" to "Bed of Roses",
            "Cranberries" to "Zombie",
            "Dire Straits" to "Sultans of Swing",
            "Eagles" to "Hotel California",
            "Illés" to "Az utcán",
            "Robert Palmer" to "Addicted to Love",
            "Talisman" to "Numai una",
            "Utazók" to "Elmegyek",
        ).mapIndexed { index, (artist, title) ->
            "songs/campfire_tests-search_transition_$index.cho" to
                "{title: $title}\n{artist: $artist}\n{key: E}\n{tempo: 120}\n{tag: Pop}\n{meta: language en}\n\n[E]Words [A]here\n"
                    .encodeToByteArray()
        }.toMap()
    }
}
