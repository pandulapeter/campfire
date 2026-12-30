/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.tuner

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.tuner_play_a_note
import com.pandulapeter.campfire.presentation.resources.tuner_strings_description
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the Tuner tab shows and what can be scrolled to where the window has no room for all of it. */
@OptIn(ExperimentalTestApi::class)
internal class TunerRoomTest {

    @Test
    fun `the strings are scrolled to where the window has room for the display alone and the tab opens again at the reading`() =
        runTunerTest(TestWindow(width = 568.dp, height = 480.dp)) {
            val reading = hasContentDescription(string(Res.string.tuner_play_a_note))
            val top = onNode(reading).fetchSemanticsNode().positionInRoot.y
            val roomEnd = onNode(hasContentDescription(string(Res.string.metronome)) and hasClickAction()).fetchSemanticsNode().boundsInRoot.top
            assertScrolledTo(string(Res.string.tuner_strings_description), roomEnd)
            assertTrue(onNode(reading).fetchSemanticsNode().positionInRoot.y < top, "The reading did not scroll away.")
            runOnIdle { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Metronome) }
            waitForIdle()
            runOnIdle { viewModel.navigator.selectTopLevelDestination(CampfireDestination.Tuner) }
            waitForIdle()
            assertEquals(top, onNode(reading).fetchSemanticsNode().positionInRoot.y)
        }

    private fun AppTestScope.assertScrolledTo(name: String, roomEnd: Float) {
        val row = hasText(name)
        // Scrolling to it in a page with no height would never end.
        assertTrue(onNode(hasScrollAction() and hasAnyDescendant(row)).fetchSemanticsNode().size.height > 40, "The page holding $name has no room.")
        onNode(row).performScrollTo()
        waitForIdle()
        val top = onNode(row).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top in 0f..<roomEnd, "$name is at $top, past the room that ends at $roomEnd.")
    }

    /** The tab listening and hearing nothing yet, which its display is as tall for as for a note. */
    private fun runTunerTest(window: TestWindow, test: AppTestScope.() -> Unit) = runAppTest(window = window) {
        runOnIdle {
            viewModel.tunerController.requestMicrophone()
            viewModel.navigator.selectTopLevelDestination(CampfireDestination.Tuner)
        }
        waitForIdle()
        test()
    }
}
