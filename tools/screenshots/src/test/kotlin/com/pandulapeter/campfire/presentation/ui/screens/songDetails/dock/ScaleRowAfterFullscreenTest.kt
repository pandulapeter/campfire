/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** The dock's scale chips as a song leaves its fullscreen mode: seen only where they stay, whatever the way back shows meanwhile. */
@OptIn(ExperimentalTestApi::class)
internal class ScaleRowAfterFullscreenTest {

    @Test
    fun `the scale chips come back in their order as the song leaves the fullscreen mode`() = runKeysTest(THREE_KEYS) { leaveFullscreen() }

    @Test
    fun `the scale row comes back scrolled past the home scales a page does not play`() = runKeysTest(HOME_AND_BRIDGE) { leaveFullscreen() }

    @Test
    fun `the scale chips come back in their order as the window lands from the full screen`() = runKeysTest(THREE_KEYS, arrivalFrames = LANDING_FRAMES) {
        windowPhase = WindowPhase.LANDING
        leaveFullscreen()
        windowPhase = WindowPhase.AT_REST
    }

    @Test
    fun `the chords come back in their order with the scales they share a short window’s one row with`() =
        runKeysTest(THREE_KEYS, window = SHORT_WINDOW) { leaveFullscreen() }

    /** On every page of the song, whose groups on the screen the fullscreen mode's longer page changes on some. */
    private fun runKeysTest(song: String, arrivalFrames: Int = ARRIVAL_FRAMES, window: TestWindow = TestWindow.PHONE, leave: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf("songs/campfire_tests-keys.cho" to song.encodeToByteArray()),
        platform = ImpersonatedPlatform.WINDOWS,
        window = window,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        repeat(PAGES) { page ->
            press(Key.F)
            waitForIdle()
            mainClock.autoAdvance = false
            leave()
            val frames = List(FRAMES) {
                mainClock.advanceTimeByFrame()
                runWithoutImplicitWait { chips() }
            }
            mainClock.autoAdvance = true
            waitForIdle()
            val end = chips()
            assertTrue(end.isNotEmpty(), "There are no scale chips on page $page.")
            assertTrue(frames.drop(arrivalFrames).all { it == end }, "On page $page the chips moved after they had come back, to $end: ${frames.distinct()}")
            press(Key.DirectionDown)
            waitForIdle()
        }
    }

    private fun AppTestScope.leaveFullscreen() = press(Key.F)

    private fun AppTestScope.press(key: Key) = onRoot().performKeyInput { pressKey(key) }

    /** The titles and chips of the scale row, the chords in it included, and where each is. */
    private fun AppTestScope.chips() = onAllNodes(SCALE_ROW).fetchSemanticsNodes().flatMap { row ->
        row.children.map { it.config.getOrNull(SemanticsProperties.Text)?.joinToString() to it.positionInRoot.x }
    }
}

private val SCALE_ROW = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and hasAnyChild(isHeading())

/** A phone on its side. */
private val SHORT_WINDOW = TestWindow(width = 640.dp, height = 360.dp)

private const val TITLE = "Three Keys"

/** More steps than the song has pages. */
private const val PAGES = 12

/** Longer than the dock takes to come back and its order to settle after. */
private const val FRAMES = 150

/** The frames the bars take to come to rest and the song to be laid out for it, in which the chips are not seen yet. */
private const val ARRIVAL_FRAMES = 40

/** The same where the window lands with everything at its place. */
private const val LANDING_FRAMES = 6

/** Verses in C, E flat, and A, each a scale group of its own. */
private val THREE_KEYS = song(C_LINE to 3, "{key: Eb}\n$E_FLAT_LINE" to 3, "{key: A}\n[A]One [F#m]two [D]three [E]four" to 3)

/** A song in C but for a stretch in E flat, longer than a page, which the home scales are not for. */
private val HOME_AND_BRIDGE = song(C_LINE to 4, E_FLAT_LINE to 3, C_LINE to 4)

private const val C_LINE = "[C]One [Am]two [F]three [G]four"
private const val E_FLAT_LINE = "[Eb]One [Cm]two [Ab]three [Bb]four"

/** Each part's first lines and how many sections of its last one it holds. */
private fun song(vararg parts: Pair<String, Int>) = buildString {
    appendLine("{title: $TITLE}\n{key: C}")
    parts.forEachIndexed { index, (text, sections) ->
        val kind = if (index % 2 == 0) "verse" else "bridge"
        text.lines().dropLast(1).forEach(::appendLine)
        repeat(sections) {
            appendLine("{start_of_$kind}")
            repeat(5) { appendLine(text.lines().last()) }
            appendLine("{end_of_$kind}")
        }
    }
}
