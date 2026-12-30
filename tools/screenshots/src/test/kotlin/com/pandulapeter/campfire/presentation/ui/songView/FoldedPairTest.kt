/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Two short sections of a song in a window with room for one column: side by side where they are about as tall as each
 * other, one above the other where they are not, and left so as one of them is folded.
 */
@OptIn(ExperimentalTestApi::class)
internal class FoldedPairTest {

    @Test
    fun `folding one of two verses side by side leaves its header where it was pressed`() = runWith(first = verse(5), second = verse(5)) {
        val opened = headerAt(SECOND)
        assertTrue(opened.x > headerAt(FIRST).x)
        fold(SECOND)
        assertEquals(opened, headerAt(SECOND))
    }

    @Test
    fun `a verse stays under a line of chords as it is folded`() = runWith(first = "[D] [F#m] [G] [A]", second = verse(9)) {
        assertStacked()
        fold(SECOND)
        assertStacked()
    }

    private fun runWith(first: String, second: String, test: AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow(width = 760.dp, height = 1136.dp),
        libraryFiles = mapOf("songs/campfire_tests-two_sections.cho" to "{title: $TITLE}\n{sov: $FIRST}\n$first\n{eov}\n\n{sov: $SECOND}\n$second\n{eov}\n".encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        test()
    }

    private fun verse(lineCount: Int) = (1..lineCount).joinToString("\n") { "[D]Words of [G]line $it" }

    private fun AppTestScope.fold(header: String) {
        tap(hasText(header) and hasClickAction())
        // Past the time a fold holds the columns in place, after which they may move.
        mainClock.advanceTimeBy(3_000)
        waitForIdle()
    }

    private fun AppTestScope.assertStacked() {
        assertEquals(headerAt(FIRST).x, headerAt(SECOND).x)
        assertTrue(headerAt(FIRST).y < headerAt(SECOND).y)
    }

    private fun AppTestScope.headerAt(header: String): Offset = onNode(hasText(header) and hasClickAction()).fetchSemanticsNode().boundsInRoot.topLeft
}

private const val TITLE = "Two sections"
private const val FIRST = "Opening"
private const val SECOND = "Following"
