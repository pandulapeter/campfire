/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.onboarding_chords_title
import com.pandulapeter.campfire.presentation.resources.onboarding_instrument_title
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_only_sing
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_scales
import com.pandulapeter.campfire.presentation.resources.onboarding_singer_tools_tuner
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.resources.onboarding_sync_title
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_title
import com.pandulapeter.campfire.presentation.resources.settings_accent_color
import com.pandulapeter.campfire.presentation.resources.settings_user_interface_theme_color_blue
import com.pandulapeter.campfire.presentation.resources.tuner_tuning_standard
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.navigation.OnboardingStep
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openOnboardingLastPage
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** The onboarding's answers that change what its later pages ask, and the way out over them. */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingAnswersFlowTest {

    @Test
    fun `somebody who only sings is asked nothing about chords, and is again once they play`() = runAppTest(isFirstRun = true) {
        next()
        waitForPage(Res.string.onboarding_instrument_title)
        val onlySing = hasText(string(Res.string.onboarding_only_sing)) and isToggleable()
        val place = onNode(onlySing).fetchSemanticsNode().boundsInRoot
        tap(onlySing)
        waitForLibrary { storedPreferences()["isLyricsOnlyModeEnabled"]?.jsonPrimitive?.content == "true" }
        waitForIdle()
        assertEquals(place, onNode(onlySing).fetchSemanticsNode().boundsInRoot, "The switch moved from under the finger.")
        assertEquals(0, count(hasText(string(Res.string.instrument_guitar), substring = true)), "The instrument is still asked of somebody who only sings.")
        next()
        waitForPage(Res.string.onboarding_sync_title)
        pressBack()
        waitForPage(Res.string.onboarding_instrument_title)
        tap(onlySing)
        waitForLibrary { storedPreferences()["isLyricsOnlyModeEnabled"]?.jsonPrimitive?.content != "true" }
        next()
        waitForPage(Res.string.onboarding_chords_title)
    }

    @Test
    fun `a singer picks the tools to keep, and playing after all brings back the ones dropped`() = runAppTest(isFirstRun = true) {
        next()
        waitForPage(Res.string.onboarding_instrument_title)
        val onlySing = hasText(string(Res.string.onboarding_only_sing)) and isToggleable()
        val tuner = hasText(string(Res.string.onboarding_singer_tools_tuner), substring = true) and isToggleable()
        assertEquals(0, count(tuner), "A player is asked about a singer's tools.")
        tap(onlySing)
        waitForLibrary { storedPreferences()["isLyricsOnlyModeEnabled"]?.jsonPrimitive?.content == "true" }
        waitForIdle()
        assertEquals("chromatic", storedTunerMode(), "The tuner listens for the strings of somebody who only sings.")
        tap(tuner)
        waitForLibrary { storedPreferences()["isTunerEnabled"]?.jsonPrimitive?.content == "false" }
        next()
        waitForPage(Res.string.onboarding_sync_title)
        pressBack()
        waitForPage(Res.string.onboarding_instrument_title)
        tap(onlySing)
        waitForLibrary { storedPreferences()["isTunerEnabled"]?.jsonPrimitive?.content != "false" }
        assertEquals(true, storedTunerMode().let { it == null || it == "strings" }, "The tuner does not listen for the player's strings again.")
    }

    @Test
    fun `the whole height of the instrument and its tuning answers a tap, after the singing was tried too`() = runAppTest(isFirstRun = true) {
        next()
        waitForPage(Res.string.onboarding_instrument_title)
        val onlySing = hasText(string(Res.string.onboarding_only_sing)) and isToggleable()
        repeat(2) {
            listOf(Res.string.instrument_guitar to DialogType.Instrument, Res.string.tuner_tuning_standard to DialogType.Tuning).forEach { (half, dialog) ->
                val node = onNode(hasText(string(half), substring = true) and hasClickAction())
                listOf(0.1f, 0.5f, 0.95f).forEach { height ->
                    node.performTouchInput { click(percentOffset(0.5f, height)) }
                    waitForIdle()
                    assertEquals<Any?>(dialog, runOnIdle { viewModel.dialogHost.visibleDialog.value }, "A tap at $height of the height opened nothing.")
                    pressBack()
                    waitForIdle()
                }
            }
            repeat(2) {
                tap(onlySing)
                waitForIdle()
            }
        }
    }

    @Test
    fun `playing after all leaves a tool off that was off before the singing`() = runAppTest(extraPreferences = mapOf("areScalesEnabled" to JsonPrimitive(false))) {
        runOnIdle { viewModel.navigator.openOnboarding(isOpenedFromSettings = true, step = OnboardingStep.INSTRUMENT) }
        waitForPage(Res.string.onboarding_instrument_title)
        val onlySing = hasText(string(Res.string.onboarding_only_sing)) and isToggleable()
        tap(onlySing)
        waitForLibrary { storedPreferences()["isLyricsOnlyModeEnabled"]?.jsonPrimitive?.content == "true" }
        waitForIdle()
        tap(hasText(string(Res.string.onboarding_singer_tools_scales), substring = true) and isToggleable())
        waitForLibrary { storedPreferences()["areScalesEnabled"]?.jsonPrimitive?.content != "false" }
        waitForIdle()
        tap(onlySing)
        waitForLibrary { storedPreferences()["areScalesEnabled"]?.jsonPrimitive?.content == "false" }
    }

    @Test
    fun `the chords’ page offers an accent only beside a theme color that takes one`() = runAppTest(isFirstRun = true) {
        val accent = hasText(string(Res.string.settings_accent_color))
        repeat(2) { next() }
        waitForPage(Res.string.onboarding_chords_title)
        assertEquals(0, count(accent), "An accent is offered beside the app's own colors.")
        repeat(2) { pressBack() }
        waitForPage(Res.string.onboarding_welcome_title)
        tap(hasContentDescription(string(Res.string.settings_user_interface_theme_color_blue)))
        waitForLibrary { storedPreferences()["themeColor"] != null }
        repeat(2) { next() }
        waitForPage(Res.string.onboarding_chords_title)
        assertEquals(1, count(accent), "No accent is offered beside a color that takes one.")
    }

    @Test
    fun `every page but the last can be skipped from, and skipping leaves the onboarding for good`() = runAppTest(isFirstRun = true) {
        val skip = hasText(string(Res.string.onboarding_skip)) and hasClickAction()
        waitForPage(Res.string.onboarding_welcome_title)
        openOnboardingLastPage()
        waitForIdle()
        assertEquals(0, count(skip), "The last page can be skipped from.")
        while (!isOnPage(Res.string.onboarding_welcome_title)) {
            pressBack()
            assertEquals(1, count(skip), "A page before the last cannot be skipped from.")
        }
        repeat(2) { next() }
        waitForPage(Res.string.onboarding_chords_title)
        tap(skip)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { count(hasText(string(Res.string.onboarding_chords_title))) == 0 }
        restart()
        waitForIdle()
        assertEquals(0, count(hasText(string(Res.string.onboarding_welcome_title))), "A skipped onboarding came back.")
    }

    @Test
    fun `a double tap on Back stops at the first page rather than leaving the onboarding`() = runAppTest(isFirstRun = true) {
        waitForPage(Res.string.onboarding_welcome_title)
        next()
        waitForPage(Res.string.onboarding_instrument_title)
        onNode(hasText(string(Res.string.back)) and hasClickAction()).performTouchInput { doubleClick() }
        waitForIdle()
        assertEquals(true, isOnPage(Res.string.onboarding_welcome_title), "A second tap on Back left the onboarding.")
    }

    private fun AppTestScope.storedTunerMode() = storedPreferences()["tunerSettings"]?.jsonObject?.get("mode")?.jsonPrimitive?.content

    private fun AppTestScope.next() = tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())

    private fun AppTestScope.count(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size

    private fun AppTestScope.waitForPage(title: StringResource) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnPage(title) }

    /** Whether the page titled [title] is the one in the window, rather than one the pager keeps beside it. */
    private fun AppTestScope.isOnPage(title: StringResource) = onAllNodes(hasText(string(title))).fetchSemanticsNodes().any {
        it.boundsInRoot.width > 0f && it.boundsInRoot.left >= 0f && it.boundsInRoot.right <= TestWindow.PHONE.width.value
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
