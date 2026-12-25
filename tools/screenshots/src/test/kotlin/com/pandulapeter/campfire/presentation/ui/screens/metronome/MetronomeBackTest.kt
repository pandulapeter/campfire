/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.metronome

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A step back from the Metronome tab while its click plays: it stops the click, and only the next one leaves the tab. */
@OptIn(ExperimentalTestApi::class)
internal class MetronomeBackTest {

    @Test
    fun `a back gesture dragged shows the click stopped and stops it only once let go of`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        // A desktop window's rail lists every main screen, the tools among them.
        val tab = string(Res.string.metronome)
        tap((hasText(tab) or hasContentDescription(tab)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        val stop = hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()
        onRoot().performKeyInput { pressKey(Key.M) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().isNotEmpty() }

        startBackGesture()
        dragBackGesture(0.5f)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "The click stopped while the gesture was still dragged.")
        cancelBackGesture()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "A gesture called off stopped the click.")

        swipeBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Stopped }
        assertEquals(CampfireDestination.Metronome, viewModel.navigator.backStack.last(), "The step back that stopped the click left the tab too.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.navigator.backStack.lastOrNull().let { it != null && it != CampfireDestination.Metronome } }
    }
}

private const val TIMEOUT_MILLIS = 5_000L
