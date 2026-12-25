/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.AppLocale
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class CampfireTooltipTest {

    private var controlTop by mutableStateOf(200.dp)

    @Test
    fun `a control the mouse moves onto and rests on names itself`() = runTooltipTest {
        moveMouseTo(Offset(20f, 20f))
        moveMouseTo(Offset(20f, 210f))
        moveMouseTo(Offset(20f, 220f))
        assertTooltips(1)
    }

    @Test
    fun `a control sliding under a resting mouse names itself only once the mouse moves`() = runTooltipTest {
        moveMouseTo(Offset(20f, 60f))
        moveMouseTo(Offset(20f, 20f))
        controlTop = 0.dp
        assertTooltips(0)
        moveMouseTo(Offset(24f, 20f))
        assertTooltips(1)
    }

    @Test
    fun `a tooltip is written in the direction of the app’s language whatever lies under it`() {
        val language = currentLanguage.value
        currentLanguage.value = AppLocale.HE
        try {
            runTooltipTest {
                moveMouseTo(Offset(20f, 210f))
                moveMouseTo(Offset(20f, 220f))
                assertTooltips(1)
                assertEquals(ResolvedTextDirection.Rtl, onNode(hasText(LABEL)).fetchSemanticsNode().textLayout.getParagraphDirection(0))
            }
        } finally {
            currentLanguage.value = language
        }
    }

    private fun runTooltipTest(test: suspend ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent {
            CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                Box(modifier = Modifier.fillMaxSize().testTag(WINDOW)) {
                    CampfireTooltip(modifier = Modifier.offset(y = controlTop), label = LABEL) { Box(modifier = Modifier.size(40.dp)) }
                }
            }
        }
        test()
    }

    private fun ComposeUiTest.moveMouseTo(position: Offset) = onNodeWithTag(WINDOW).performMouseInput { moveTo(position) }

    private fun ComposeUiTest.assertTooltips(count: Int) {
        waitForIdle()
        mainClock.advanceTimeBy(HOVER_DELAY_MILLIS * 2)
        waitForIdle()
        onAllNodes(hasText(LABEL)).assertCountEquals(count)
    }

    private companion object {
        const val WINDOW = "window"
        const val LABEL = "Chord"
    }
}
