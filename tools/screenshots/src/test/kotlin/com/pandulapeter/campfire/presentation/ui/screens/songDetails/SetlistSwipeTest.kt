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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ScrollWheel
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.ui.platform.wheelNotchDistance
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Swipes over a setlist's songs, a trackpad's far longer than a song: each is one step, a column or a page of the song or one
 * song on, so that nothing goes by unread.
 */
@OptIn(ExperimentalTestApi::class)
internal class SetlistSwipeTest {

    @Test
    fun `each swipe across a strip turns one column and only one at its end turns the song`() = runSetlistTest {
        assertTrue(swipesTo("Closing A") { swipe() } > 1, "One swipe went over all the columns of a song.")
        swipe()
        assertInView("A swipe at the end of the first song did not rest at the start of the second.", "Opening B")
        swipesTo("Closing B") { swipe() }
        swipe()
        assertInView("A swipe at the end of the second song did not rest at the start of the last.", "Opening C")
        swipe(direction = -1)
        assertInView("A swipe back did not rest at the end of the song before.", "Closing B")
    }

    @Test
    fun `each swipe of a finger across a strip turns one column and only one at its end turns the song`() = runSetlistTest {
        assertTrue(swipesTo("Closing A") { flick() } > 1, "One swipe went over all the columns of a song.")
        flick()
        assertInView("A swipe at the end of the first song did not rest at the start of the second.", "Opening B")
        flick(direction = -1)
        assertInView("A swipe back did not rest at the end of the song before.", "Closing A")
    }

    @Test
    fun `a finger’s swipe that scrolls a strip to its end stops there`() = runSetlistTest {
        swipesTo("Closing A") { flick(reach = LONG_REACH) }
        flick(reach = LONG_REACH)
        assertInView("A swipe at the end of the first song did not rest at the start of the second.", "Opening B")
    }

    @Test
    fun `a slow swipe drags a strip and lets it rest on a column`() = runSetlistTest {
        dragSlowly(steps = 5)
        assertInView("A strip dragged a little way did not come back.", "Opening A")
        swipesTo("Closing A") { dragSlowly(steps = 80) }
        dragSlowly(steps = 20)
        assertInView("A slow swipe at the end of a strip did not turn to the next song.", "Opening B")
    }

    @Test
    fun `a finger that goes on outside a small window turns one song or page at most`() {
        for (layout in SongLayout.entries) runSetlistTest(first = shortSong("A"), songLayout = layout, window = TestWindow.PHONE) {
            flick(reach = FAR_REACH)
            assertInView("One drag did not turn one song of a setlist in $layout.", "Opening B")
        }
        for (pageTurn in PageTurn.entries) {
            val counts = listOf(0.4f, FAR_REACH).map { reach ->
                var count = 0
                runSetlistTest(window = TestWindow.PHONE, pageTurn = pageTurn) {
                    count = swipesTo("Closing A") { flick(reach = reach, isDown = pageTurn == PageTurn.PAGE) }
                }
                count
            }
            assertEquals(counts.first(), counts.last(), "A long drag took the song further than a short one, turned by $pageTurn.")
        }
    }

    @Test
    fun `a short flick at the end of a strip turns the song too`() = runSetlistTest {
        swipesTo("Closing A") { flick() }
        flick(reach = SHORT_REACH)
        assertInView("A flick over less than half of the window did not turn to the next song.", "Opening B")
    }

    @Test
    fun `a song whose chords take a panel from the page as it comes in rests in its place`() {
        val turns = listOf<Pair<String, AppTestScope.() -> Unit>>("trackpad" to { swipe() }, "finger" to { flick() }, "short flick" to { flick(reach = SHORT_REACH) })
        for ((name, turn) in turns) runSetlistTest(first = shortSong("A"), pageTurn = PageTurn.PAGE) {
            turn()
            val second = startOf("Opening B")
            turn()
            assertEquals(startOf("Opening C"), second, "The $name left the pager beside the song.")
        }
    }

    @Test
    fun `quick swipes across are each a step`() = runSetlistTest(second = shortSong("B"), first = shortSong("A")) {
        swipe(isSettled = false)
        swipe()
        assertInView("Two quick swipes did not turn two songs.", "Opening C")
    }

    @Test
    fun `a swipe across a strip turns one song in a right-to-left interface`() =
        runSetlistTest(first = shortSong("A"), appearance = TestAppearance(language = AppLanguage.HEBREW)) {
            swipe(direction = -1)
            assertInView("A swipe did not rest on the next song.", "Opening B")
            flick(direction = -1, reach = SHORT_REACH)
            assertInView("A finger’s flick did not rest on the next song.", "Opening C")
        }

    @Test
    fun `each swipe down turns one page and never the song`() = runSetlistTest(pageTurn = PageTurn.PAGE) {
        assertTrue(swipesTo("Closing A") { swipe(wheel = ScrollWheel.Vertical) } > 1, "One swipe went over all the pages of a song.")
        swipe(wheel = ScrollWheel.Vertical)
        assertInView("A swipe down left the song.", "Closing A")
    }

    @Test
    fun `a swipe sideways turns one song read in pages down`() = runSetlistTest(pageTurn = PageTurn.PAGE) {
        swipe()
        assertInView("A swipe did not rest on the next song.", "Opening B")
        flick()
        assertInView("A finger’s swipe did not rest on the next song.", "Opening C")
    }

    @Test
    fun `a song in one column scrolls by all of a swipe down and turns by one sideways`() = runSetlistTest(songLayout = SongLayout.CONTINUOUS) {
        swipe(wheel = ScrollWheel.Vertical)
        assertInView("A swipe down did not scroll the song by all of its momentum.", "Closing A")
        swipe()
        assertInView("A swipe did not rest on the next song.", "Opening B")
    }

    private fun runSetlistTest(
        first: String = longSong("A"),
        second: String = longSong("B"),
        appearance: TestAppearance = TestAppearance(),
        pageTurn: PageTurn = PageTurn.COLUMN,
        songLayout: SongLayout = SongLayout.PAGES,
        window: TestWindow = TestWindow.DESKTOP,
        test: AppTestScope.() -> Unit,
    ) = runAppTest(
        window = window,
        pageTurn = pageTurn,
        songLayout = songLayout,
        appearance = appearance,
        libraryFiles = mapOf(
            "songs/nobody-a.cho" to first.encodeToByteArray(),
            "songs/nobody-b.cho" to second.encodeToByteArray(),
            "songs/nobody-c.cho" to longSong("C").encodeToByteArray(),
            "setlists/friday.setlist.json" to
                """{"title": "Friday", "songs": [{"file": "nobody-a.cho"}, {"file": "nobody-b.cho"}, {"file": "nobody-c.cho"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Swiped A", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Swiped A", substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { linesInView() == listOf("Opening A") }
        waitForIdle()
        test()
    }

    /** How many swipes it takes until the only line in view is [line]. */
    private fun AppTestScope.swipesTo(line: String, swipe: () -> Unit): Int {
        repeat(MAX_SWIPES) { count ->
            swipe()
            if (linesInView() == listOf(line)) return count + 1
        }
        fail("$line was not reached in $MAX_SWIPES swipes, but ${linesInView()}.")
    }

    /** A trackpad's swipe with its momentum, after the pause that ends the one before; [isSettled] waits for what it moved. */
    private fun AppTestScope.swipe(direction: Int = 1, wheel: ScrollWheel = ScrollWheel.Horizontal, isSettled: Boolean = true) {
        onRoot().performMouseInput {
            advanceEventTime(PAUSE_MILLIS)
            moveTo(center)
            SWIPE.forEach { distance ->
                scroll(direction * distance / wheelNotchDistance.value, wheel)
                advanceEventTime(STEP_MILLIS)
            }
        }
        if (isSettled) waitForIdle()
    }

    private fun AppTestScope.dragSlowly(steps: Int) {
        onRoot().performMouseInput {
            advanceEventTime(PAUSE_MILLIS)
            moveTo(center)
            repeat(steps) {
                scroll(DRAG_STEP / wheelNotchDistance.value, ScrollWheel.Horizontal)
                advanceEventTime(STEP_MILLIS)
            }
        }
        waitForIdle()
    }

    /** A finger's quick swipe over [reach] of the window, on to what is at the right, or below, where [direction] is positive. */
    private fun AppTestScope.flick(direction: Int = 1, reach: Float = 0.5f, isDown: Boolean = false) {
        onRoot().performTouchInput {
            val way = if (isDown) Offset(0f, direction * height.toFloat()) else Offset(direction * width.toFloat(), 0f)
            // Down from the middle, as a phone's dock is under the song.
            val start = if (isDown) center else center + way / 4f
            swipe(start = start, end = start - way * reach, durationMillis = if (reach > 1) 400 else 80)
        }
        waitForIdle()
    }

    private fun AppTestScope.assertInView(message: String, line: String) = assertEquals(listOf(line), linesInView(), message)

    private fun AppTestScope.startOf(line: String) = onNode(hasText(line, substring = true) and !hasClickAction(), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x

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
        const val SHORT_REACH = 0.25f
        const val LONG_REACH = 0.7f
        const val FAR_REACH = 3f
        const val MAX_SWIPES = 20
        const val DRAG_STEP = 10f
        const val STEP_MILLIS = 16L

        /** Between two swipes, the fingers lifted and put down again. */
        const val PAUSE_MILLIS = 100L

        /** In dp: the gathering of speed, and the momentum. */
        val SWIPE = listOf(5f, 15f, 45f, 110f, 200f, 240f) + generateSequence(220f) { it * 0.93f }.takeWhile { it > 1f }

        fun shortSong(name: String) = "{title: Swiped $name}\n{artist: Nobody}\n\nOpening $name\n"

        fun longSong(name: String) = buildString {
            append(shortSong(name)).append("\n")
            repeat(6) { verse -> append("{start_of_verse}\n").also { repeat(6) { append("Verse $verse has [G]words in line $it\n") } }.append("{end_of_verse}\n\n") }
            append("Closing $name\n")
        }
    }
}
