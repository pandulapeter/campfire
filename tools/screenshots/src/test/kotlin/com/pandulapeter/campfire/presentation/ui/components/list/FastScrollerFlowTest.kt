/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.add_songs_hint_title
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The songs list's fast scroller, held as a user holds it: a short library (the two demo songs) ends in the tall hint on
 * importing, so the estimated size of the list, and with it a free thumb's height, changes as the list scrolls.
 */
internal class FastScrollerFlowTest {

    @Test
    fun `a thumb held near the bottom of a short list of uneven rows never moves the list against it and ends at its end`() = runAppTest(
        window = TestWindow.PHONE_ON_ITS_SIDE,
    ) {
        val hint = string(Res.string.add_songs_hint_title)
        val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
        val x = list.right - SCROLLER_INSET
        val start = Offset(x, list.top + list.height * 0.4f)
        onRoot().performMouseInput {
            moveTo(start)
            press()
        }
        waitForIdle()
        val tops = mutableListOf(hintTop(hint))
        // Down in small steps past the track's bottom, as a finger resting near it does, every step a frame of its own.
        var y = start.y
        while (y < list.bottom + PAST_THE_TRACK) {
            y += STEP
            onRoot().performMouseInput { moveTo(Offset(x, y)) }
            waitForIdle()
            tops += hintTop(hint)
            assertTrue(tops.last() <= tops[tops.lastIndex - 1] + TOLERANCE, "The list moved back as the thumb was dragged down to $y: $tops.")
        }
        onRoot().performMouseInput { release() }
        waitForIdle()
        // The thumb held against the bottom of the track has the list at its end, which a scroll cannot take further.
        val end = hintTop(hint)
        onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, list.height) }
        waitForIdle()
        assertEquals(end, hintTop(hint), "The thumb at the bottom of the track left the list short of its end.")
    }

    private fun AppTestScope.hintTop(hint: String) = onNode(hasText(hint), useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y

    private companion object {
        /** Inside the scroller's column, which stands at the list's end edge. */
        const val SCROLLER_INSET = 6f
        const val STEP = 3f
        const val PAST_THE_TRACK = 20f
        const val TOLERANCE = 0.5f
    }
}
