/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_step
import com.pandulapeter.campfire.presentation.resources.backing_tracks
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.openSettingsTab
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The Backing screen played: its draft reaches the engine and the step and the bar being heard light; a chord picked in
 * the chord lane reaches the playing loop from the next beat, never starting it over, and is kept in the draft through
 * a second start, and the Features switch takes the screen away.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingFlowTest {

    @Test
    fun `the Backing screen plays its draft and an edit in the chord lane reaches it from the next beat`() = runAppTest {
        openBacking()
        val firstStep = hasContentDescription(string(Res.string.backing_step, 2)) and hasClickAction()
        val thirdBar = laneBar(3)
        val unlitStep = colorOf(firstStep)
        val unlitBar = colorOf(thirdBar)

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(firstStep) != unlitStep && colorOf(thirdBar) != unlitBar }

        tap(laneBar(2))
        tap(hasText("A") and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.updatesFromNextBar.isNotEmpty() }
        assertEquals(listOf(false), metronome.updatesFromNextBar.distinct(), "An edit did not reach the engine from the next beat.")
        assertEquals(1, metronome.starts, "An edit started the backing over.")
        pressBack()
        assertEquals("A", onNode(laneBar(2)).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        // The loop kept its place: the bar heard is the third still, lit as it was.
        metronome.beat(beatIndex = 1, accompanimentBar = 2)
        waitForIdle()
        assertNotEquals(unlitBar, colorOf(thirdBar))
        waitForLibrary { storedPreferences()["backingDraft"]?.jsonPrimitive?.contentOrNull?.contains("| A . . . |") == true }

        restart()
        openBacking()
        assertEquals("A", onNode(laneBar(2)).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun `the Features switch takes the Backing screen away`() = runAppTest {
        openBacking()
        openSettingsTab(string(Res.string.settings_features))
        val switch = hasText(string(Res.string.backing_tracks)) and isToggleable()
        onNode(switch).performScrollTo()
        onNode(switch).performSemanticsAction(SemanticsActions.OnClick)
        waitForLibrary { storedPreferences()["areBackingTracksEnabled"]?.jsonPrimitive?.boolean == false }
        repeat(2) { pressBack() }
        waitForIdle()
        assertFalse(CampfireDestination.Backing in runOnIdle { viewModel.navigator.backStack.toList() })
        tap(hasText(string(Res.string.tools)) and hasClickAction())
        val backing = string(Res.string.backing)
        assertTrue(onAllNodes((hasText(backing) or hasContentDescription(backing)) and hasClickAction()).fetchSemanticsNodes().isEmpty())
    }

    private fun AppTestScope.laneBar(number: Int) = hasContentDescription(string(Res.string.backing_bar, number)) and hasClickAction()

    /** The color [matcher]'s first node is filled with, read off its top edge, clear of its text and rounded corners. */
    private fun AppTestScope.colorOf(matcher: SemanticsMatcher): Color {
        val node = onAllNodes(matcher)[0]
        node.performScrollTo()
        val pixels = node.captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 5]
    }
}

private const val TIMEOUT_MILLIS = 10_000L
