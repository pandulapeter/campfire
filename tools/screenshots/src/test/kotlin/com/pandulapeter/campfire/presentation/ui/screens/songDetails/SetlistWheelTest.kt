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
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A trackpad's sideways swipes over a setlist's songs turned by column, each far longer than a song: one stops at the end
 * of the song it scrolls, and one begun there turns to the next song and rests on it, however much of it is left, so that
 * no column goes by unread.
 */
@OptIn(ExperimentalTestApi::class)
internal class SetlistWheelTest {

    @Test
    fun `each swipe scrolls to the end of a song or turns to the next one and never both`() = runSetlistTest {
        swipe()
        assertInView("A swipe longer than the song did not rest at its end.", "Closing A")
        swipe()
        assertInView("A swipe begun at the end of the first song did not rest at the start of the second.", "Opening B")
        swipe()
        assertInView("A swipe did not rest at the end of the second song.", "Closing B")
        swipe()
        assertInView("A swipe begun at the end of the second song did not rest at the start of the last.", "Opening C")
        swipe()
        assertInView("A swipe did not rest at the end of the last song.", "Closing C")
    }

    @Test
    fun `a swipe back turns one song too`() = runSetlistTest(opened = "C") {
        swipe(direction = -1)
        assertInView("A swipe back begun at the start of the last song did not rest on the one before.", "Opening B")
        swipe(direction = -1)
        assertInView("A swipe back begun at the start of the second song did not rest on the first.", "Opening A")
    }

    @Test
    fun `a swipe rests on a song that fits the window`() = runSetlistTest(second = shortSong("B")) {
        swipe()
        swipe()
        assertInView("A swipe went over a song with nothing to scroll.", "Opening B")
        swipe()
        assertInView("A swipe over a song with nothing to scroll did not turn to the next one.", "Opening C")
    }

    @Test
    fun `a swipe turns one song in a right-to-left interface`() = runSetlistTest(appearance = TestAppearance(language = AppLanguage.HEBREW)) {
        swipe(direction = -1)
        assertInView("A swipe did not rest on the next song.", "Opening B")
    }

    private fun runSetlistTest(
        opened: String = "A",
        second: String = longSong("B"),
        appearance: TestAppearance = TestAppearance(),
        test: AppTestScope.() -> Unit,
    ) = runAppTest(
        window = TestWindow.DESKTOP,
        pageTurn = PageTurn.COLUMN,
        appearance = appearance,
        libraryFiles = mapOf(
            "songs/nobody-a.cho" to longSong("A").encodeToByteArray(),
            "songs/nobody-b.cho" to second.encodeToByteArray(),
            "songs/nobody-c.cho" to longSong("C").encodeToByteArray(),
            "setlists/friday.setlist.json" to
                """{"title": "Friday", "songs": [{"file": "nobody-a.cho"}, {"file": "nobody-b.cho"}, {"file": "nobody-c.cho"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Swiped $opened", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Swiped $opened", substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linesInView() == listOf("Opening $opened") }
        waitForIdle()
        test()
    }

    /** Many steps closer together than the pause that ends a swipe, as a trackpad and its momentum send them, after such a pause. */
    private fun AppTestScope.swipe(direction: Int = 1) {
        onRoot().performMouseInput {
            advanceEventTime(PAUSE_MILLIS)
            moveTo(center)
            repeat(SWIPE_STEPS) {
                scroll(direction * SWIPE_STEP, ScrollWheel.Horizontal)
                advanceEventTime(STEP_MILLIS)
            }
        }
        waitForIdle()
    }

    private fun AppTestScope.assertInView(message: String, line: String) = assertEquals(listOf(line), linesInView(), message)

    /** Which songs' first and last lines are wholly in the window: one at a time, each song being longer than it or on its own. */
    private fun AppTestScope.linesInView(): List<String> {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return listOf("A", "B", "C").flatMap { listOf("Opening $it", "Closing $it") }.filter { line ->
            onAllNodes(hasText(line, substring = true), useUnmergedTree = true).fetchSemanticsNodes().any {
                SemanticsProperties.Text in it.config && !it.boundsInRoot.isEmpty && it.boundsInRoot.left >= window.left && it.boundsInRoot.right <= window.right
            }
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SWIPE_STEPS = 60
        const val SWIPE_STEP = 5f
        const val STEP_MILLIS = 16L

        /** Between two swipes, the fingers lifted and put down again. */
        const val PAUSE_MILLIS = 100L

        fun shortSong(name: String) = "{title: Swiped $name}\n{artist: Nobody}\n\nOpening $name\n"

        fun longSong(name: String) = buildString {
            append(shortSong(name)).append("\n")
            repeat(6) { verse -> append("{start_of_verse}\n").also { repeat(6) { append("Verse $verse has [G]words in line $it\n") } }.append("{end_of_verse}\n\n") }
            append("Closing $name\n")
        }
    }
}
