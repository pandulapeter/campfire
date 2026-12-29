/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A step back from the top of a setlist's song to the end of the one before it, where only one of the two has chords: the dock's
 * panel of them comes, or goes, as the songs turn, which lays the song stepped back to out anew after it was put at its end.
 */
@OptIn(ExperimentalTestApi::class)
internal class StepBackToSongTest {

    @Test
    fun `a step back to a song with chords from one without shows its end`() = assertStepsBackToEnd(hasFirstChords = true, WAYS_TO_READ_CHORDS)

    @Test
    fun `a step back to a song without chords from one with them shows its end`() = assertStepsBackToEnd(hasFirstChords = false, WAYS_TO_READ)

    @Test
    fun `a step back pressed as the songs still turn shows the end of the one before`() {
        for ((window, pageTurn) in WAYS_TO_READ_CHORDS) runSetlistTest(window, pageTurn, hasFirstChords = true) {
            for (delay in listOf(150L, 250L, 400L)) {
                goToEnd()
                mainClock.autoAdvance = false
                flickOn()
                mainClock.advanceTimeBy(delay)
                onRoot().performKeyInput { pressKey(Key.PageUp) }
                mainClock.autoAdvance = true
                rest()
                assertTrue(isInView(LAST_LINE), "The end of the song is not shown $delay ms after the flick in ${window.width} x ${window.height}, turned by $pageTurn.")
            }
        }
    }

    private fun assertStepsBackToEnd(hasFirstChords: Boolean, waysToRead: List<Pair<TestWindow, PageTurn>>) {
        for ((window, pageTurn) in waysToRead) runSetlistTest(window, pageTurn, hasFirstChords) {
            goToEnd()
            flickOn()
            rest()
            assertTrue(isInView(NEXT_SONG), "The flick did not turn to the next song.")
            onRoot().performKeyInput { pressKey(Key.PageUp) }
            rest()
            assertTrue(isInView(LAST_LINE), "The end of the song is not shown in ${window.width} x ${window.height}, turned by $pageTurn.")
        }
    }

    private fun AppTestScope.goToEnd() {
        repeat(MAX_STEPS) {
            if (isInView(LAST_LINE)) return
            onRoot().performKeyInput { pressKey(Key.PageDown) }
            waitForIdle()
        }
    }

    private fun AppTestScope.flickOn() = onRoot().performTouchInput { swipe(start = center + Offset(width / 4f, 0f), end = center - Offset(width / 4f, 0f), durationMillis = 80) }

    /** Waits until nothing lays the songs out any more, nor takes the reader along with that. */
    private fun AppTestScope.rest() {
        waitForIdle()
        mainClock.advanceTimeBy(REST_MILLIS)
        waitForIdle()
    }

    private fun AppTestScope.isInView(line: String): Boolean {
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        return onAllNodes(hasText(line), useUnmergedTree = true).fetchSemanticsNodes().any { node ->
            val bounds = node.boundsInRoot
            node.layoutInfo.isPlaced && bounds.width >= node.size.width - 1 && bounds.height >= node.size.height - 1 && bounds.left >= window.left && bounds.right <= window.right
        }
    }

    private fun runSetlistTest(window: TestWindow, pageTurn: PageTurn, hasFirstChords: Boolean, test: AppTestScope.() -> Unit) = runAppTest(
        window = window,
        pageTurn = pageTurn,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(
            "songs/stepped-0.cho" to longSong(hasChords = hasFirstChords).encodeToByteArray(),
            "songs/stepped-1.cho" to "{title: Stepped 1}\n{artist: Nobody}\n\n$NEXT_SONG${if (hasFirstChords) "" else "\n[C]with [G]chords"}\n".encodeToByteArray(),
            "setlists/stepped.setlist.json" to """{"title": "Stepped", "songs": [{"file": "stepped-0.cho"}, {"file": "stepped-1.cho"}]}""".encodeToByteArray(),
        ),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("Stepped 0", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText("Stepped 0", substring = true) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isInView("Verse 0") }
        rest()
        test()
    }

    private companion object {
        val WAYS_TO_READ = listOf(TestWindow.TABLET, TestWindow.PHONE_ON_ITS_SIDE, TestWindow.DESKTOP).flatMap { window -> PageTurn.entries.map { window to it } }

        /** Without a desktop window's columns, where the song is taken back to the columns read before it was left, its end in none of them. */
        val WAYS_TO_READ_CHORDS = WAYS_TO_READ - (TestWindow.DESKTOP to PageTurn.COLUMN)

        const val NEXT_SONG = "The next song"
        const val LAST_LINE = "The very end"
        const val MAX_STEPS = 40
        const val REST_MILLIS = 3_000L
        const val TIMEOUT_MILLIS = 10_000L

        fun longSong(hasChords: Boolean) = buildString {
            append("{title: Stepped 0}\n{artist: Nobody}\n\n")
            repeat(16) { verse ->
                append("{start_of_verse}\nVerse $verse\n")
                repeat(5) { append(if (hasChords) "with [G]words to [C]sing\n" else "with words to sing\n") }
                append("{end_of_verse}\n\n")
            }
            append("$LAST_LINE\n")
        }
    }
}
