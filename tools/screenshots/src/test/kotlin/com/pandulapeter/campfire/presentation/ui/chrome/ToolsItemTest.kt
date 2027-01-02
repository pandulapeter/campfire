/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chrome

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class ToolsItemTest {

    @Test
    fun `a rail too short for every item puts the tools behind one`() = runAppTest(window = TestWindow(width = RAIL_WIDTH, height = 400.dp)) {
        onNodeWithText(string(Res.string.tools)).assertExists()
        tools().forEach { onNodeWithText(it).assertDoesNotExist() }
    }

    @Test
    fun `a rail tall enough for every item keeps every tool on it`() = runAppTest(window = TestWindow(width = RAIL_WIDTH, height = 560.dp)) {
        onNodeWithText(string(Res.string.tools)).assertDoesNotExist()
        tools().forEach { onNodeWithText(it).assertExists() }
    }

    /** The desktop draws every item smaller than a phone does, so a shorter window holds them all. */
    @Test
    fun `a desktop window tall enough for every item as it is drawn there keeps every tool on the rail`() = runAppTest(
        window = TestWindow(width = RAIL_WIDTH, height = DESKTOP_RAIL_HEIGHT),
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        onNodeWithText(string(Res.string.tools)).assertDoesNotExist()
        tools().forEach { onNodeWithText(it).assertExists() }
        val settings = onNode(hasText(string(Res.string.settings)) and hasClickAction())
        settings.assertIsDisplayed()
        val bottom = settings.fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(bottom <= DESKTOP_RAIL_HEIGHT.value, "Settings ends at $bottom, below the window.")
    }

    @Test
    fun `a large text size groups the tools on a rail too short for them`() = runAppTest(
        window = TestWindow(width = RAIL_WIDTH, height = LARGE_TEXT_RAIL_HEIGHT),
        appearance = TestAppearance(textScale = 2f),
    ) {
        onNodeWithText(string(Res.string.tools)).assertExists()
        tools().forEach { onNodeWithText(it).assertDoesNotExist() }
        val settings = onNode(hasText(string(Res.string.settings)) and hasClickAction())
        settings.assertIsDisplayed()
        val bottom = settings.fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(bottom <= LARGE_TEXT_RAIL_HEIGHT.value, "Settings ends at $bottom, below the window.")
    }

    /** Settings out of reach on a phone on its side, where the rail is shortest, is what grouping the tools is for. */
    @Test
    fun `a phone on its side keeps settings on the rail inside the window`() = runAppTest(window = TestWindow.PHONE_ON_ITS_SIDE) {
        val settings = onNode(hasText(string(Res.string.settings)) and hasClickAction())
        settings.assertIsDisplayed()
        val bottom = settings.fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(bottom <= TestWindow.PHONE_ON_ITS_SIDE.height.value, "Settings ends at $bottom, below the window.")
    }

    private fun AppTestScope.tools() = listOf(string(Res.string.metronome), string(Res.string.tuner), string(Res.string.chords), string(Res.string.scales))
}

/** Tall enough for every item at the usual text size, and too short for them at twice it. */
private val LARGE_TEXT_RAIL_HEIGHT = 500.dp

/** Just tall enough for every item at the desktop's interface scale, and too short for them without it. */
private val DESKTOP_RAIL_HEIGHT = 420.dp

/** Wide enough for a rail rather than a navigation bar, which groups the tools at any height. */
private val RAIL_WIDTH = 800.dp
