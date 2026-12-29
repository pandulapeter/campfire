/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.settings_general
import com.pandulapeter.campfire.presentation.resources.read_only_mark
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_read_only_mode
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.flashesSeenAt
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The read only mark of every screen the mode hides something of: it opens the settings sheet on General with the mode's
 * switch pointed out, and goes with the mode.
 */
@OptIn(ExperimentalTestApi::class)
internal class ReadOnlyMarkTest {

    @Test
    fun `the songs’ mark opens the switch and goes once it is switched off`() = assertMarkLeadsToTheSwitch {}

    @Test
    fun `the setlists’ mark opens the switch and goes once it is switched off`() =
        assertMarkLeadsToTheSwitch { tap(hasText(string(Res.string.setlists)) and hasClickAction()) }

    @Test
    fun `the Backing screen’s mark opens the switch and goes once it is switched off`() = assertMarkLeadsToTheSwitch { openBacking() }

    @Test
    fun `a song’s mark opens the switch and goes once it is switched off`() = assertMarkLeadsToTheSwitch { openSong() }

    @Test
    fun `the sheet opened from a menu points nothing out`() = runReadOnlyTest {
        openBacking()
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(string(Res.string.settings)) and hasClickAction() and hasAnyAncestor(isPopup()))
        tap(hasContentDescription(string(Res.string.settings_general)) and hasClickAction() and inSheet)
        waitForIdle()
        assertEquals(listOf(false), flashesSeenAt(switch()))
    }

    private val inSheet = hasAnyAncestor(isDialog())

    private fun AppTestScope.switch() = hasText(string(Res.string.settings_read_only_mode)) and inSheet

    private fun assertMarkLeadsToTheSwitch(open: AppTestScope.() -> Unit) = runReadOnlyTest {
        open()
        val mark = hasContentDescription(string(Res.string.read_only_mark)) and hasClickAction()
        tap(mark)
        assertEquals(listOf(true), flashesSeenAt(switch()), "The switch is not pointed out.")
        tap(switch())
        waitForLibrary { storedPreferences()["isPerformanceModeEnabled"]?.jsonPrimitive?.boolean != true }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        assertTrue(onAllNodes(mark).fetchSemanticsNodes().isEmpty(), "The mark stays with the mode off.")
    }

    private fun runReadOnlyTest(test: suspend AppTestScope.() -> Unit) =
        runAppTest(extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)), test = test)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
