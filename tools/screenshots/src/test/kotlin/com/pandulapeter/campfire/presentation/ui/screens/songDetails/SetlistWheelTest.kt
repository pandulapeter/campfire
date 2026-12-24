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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** A trackpad's sideways swipe over a setlist's song turned by column: it ends with the song, and the next one turns the setlist. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistWheelTest {

    @Test
    fun `a swipe that reaches the end of a song stays there and the next one turns to the next song`() = runAppTest(
        window = TestWindow.DESKTOP,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(
            "songs/$LONG_FILE" to longSong().encodeToByteArray(),
            "songs/$NEXT_FILE" to "{title: $NEXT}\n{artist: Nobody}\n\nWords [G]alone\n".encodeToByteArray(),
            "setlists/friday.setlist.json" to """{"title": "Friday", "songs": [{"file": "$LONG_FILE"}, {"file": "$NEXT_FILE"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(LONG, substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(LONG, substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isInView(FIRST_LINE) }
        waitForIdle()
        assertTrue(!isInView(LAST_LINE), "The song fits the window, so there is nothing to scroll.")

        swipe()
        assertTrue(isInView(LAST_LINE), "A swipe longer than the song did not rest at its end.")

        swipe()
        assertTrue(isInView(NEXT_LINE), "A swipe begun at the song's end did not turn to the next song.")
    }

    /** Many steps closer together than the pause that ends a swipe, as a trackpad and its momentum send them. */
    private fun AppTestScope.swipe() {
        onRoot().performMouseInput {
            advanceEventTime(PAUSE_MILLIS)
            moveTo(center)
            repeat(SWIPE_STEPS) {
                scroll(SWIPE_STEP, ScrollWheel.Horizontal)
                advanceEventTime(STEP_MILLIS)
            }
        }
        waitForIdle()
    }

    private fun AppTestScope.isInView(line: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(line, substring = true), useUnmergedTree = true).fetchSemanticsNodes().any {
            SemanticsProperties.Text in it.config && !it.boundsInRoot.isEmpty && it.boundsInRoot.left >= window.left && it.boundsInRoot.right <= window.right
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SWIPE_STEPS = 60
        const val SWIPE_STEP = 5f
        const val STEP_MILLIS = 16L

        /** Between two swipes, the fingers lifted and put down again. */
        const val PAUSE_MILLIS = 100L

        const val LONG = "Campfire long one"
        const val NEXT = "Campfire next one"
        const val LONG_FILE = "nobody-campfire_long_one.cho"
        const val NEXT_FILE = "nobody-campfire_next_one.cho"
        const val FIRST_LINE = "Opening"
        const val LAST_LINE = "Closing"
        const val NEXT_LINE = "alone"

        fun longSong() = buildString {
            append("{title: $LONG}\n{artist: Nobody}\n\n$FIRST_LINE\n\n")
            repeat(6) { verse -> append("{start_of_verse}\n").also { repeat(6) { append("Verse $verse has [G]words in line $it\n") } }.append("{end_of_verse}\n\n") }
            append("$LAST_LINE\n")
        }
    }
}
