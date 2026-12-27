/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_drums
import com.pandulapeter.campfire.presentation.resources.backing_mix_band
import com.pandulapeter.campfire.presentation.resources.backing_mix_song
import com.pandulapeter.campfire.presentation.resources.backing_tabs
import com.pandulapeter.campfire.presentation.resources.metronome_volume
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_increase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.openTuner
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Preferences' Backing page: the reference pitch set there is the tuner's own, a kind of instrument switched off
 * takes its volume slider with it, keeping the volume for when it is switched on again, and the mix is in two sections.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingPageTest {

    @Test
    fun `a reference pitch raised on the Backing page is the one the tuner reads`() = runAppTest {
        openSettingsCategory(string(Res.string.backing))
        val increase = hasContentDescription(string(Res.string.tuner_reference_pitch_increase)) and hasClickAction()
        onNode(increase).performScrollTo()
        tap(increase)
        waitForLibrary { storedPreferences()["tunerSettings"]?.jsonObject?.get("referencePitch")?.jsonPrimitive?.int == 441 }

        openTuner()
        // The stepper's buttons carry what it reads as their state, for a screen reader: the note it tunes to with its pitch.
        val state = onNode(increase).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals(string(Res.string.tuner_reference_pitch, "A4", 441), state)
    }

    @Test
    fun `a kind switched off takes its volume slider away and switched on gets it back`() = runAppTest {
        openSettingsCategory(string(Res.string.backing))
        val drums = hasText(string(Res.string.backing_drums)) and isToggleable()
        onNode(drums).performScrollTo()
        val sliders = volumeSliderCount()

        tap(drums)
        assertEquals(sliders - 1, volumeSliderCount(), "The switched off kind’s volume slider is still there.")
        waitForLibrary { storedDrums()?.get("isMuted")?.jsonPrimitive?.boolean == true }

        tap(drums)
        assertEquals(sliders, volumeSliderCount(), "The switched on kind’s volume slider did not come back.")
        // A channel back at its defaults, its own volume and heard, is stored as no channel at all.
        waitForLibrary { storedDrums()?.get("isMuted")?.jsonPrimitive?.boolean != true }
    }

    @Test
    fun `the mix has the band’s section and the song’s own parts, which the Backing screen with neither leaves out`() = runAppTest {
        openSettingsCategory(string(Res.string.backing))
        val band = hasText(string(Res.string.backing_mix_band))
        val song = hasText(string(Res.string.backing_mix_song))
        onNode(band).performScrollTo().assertExists()
        onNode(song).performScrollTo().assertExists()
        val tabs = hasText(string(Res.string.backing_tabs)) and isToggleable()
        onNode(tabs).performScrollTo().assertExists()

        openBacking()
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction() and hasAnyAncestor(isPopup()))
        val inSheet = hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = SHEET_TIMEOUT_MILLIS) { onAllNodes(band and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(song and inSheet).assertDoesNotExist()
        onNode(tabs and inSheet).assertDoesNotExist()
    }

    @Test
    fun `the Preferences sheet of a song mixes the song’s own parts beside the band`() = runAppTest {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.backing)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        val inSheet = hasAnyAncestor(isDialog())
        onNode(hasText(string(Res.string.backing_mix_band)) and inSheet).performScrollTo().assertExists()
        onNode(hasText(string(Res.string.backing_mix_song)) and inSheet).performScrollTo().assertExists()
        onNode(hasText(string(Res.string.backing_tabs)) and isToggleable() and inSheet).performScrollTo().assertExists()
    }

    private fun AppTestScope.storedDrums() = storedPreferences()["backingMixer"]?.jsonObject?.get(BackingMixKind.DRUMS.id)?.jsonObject

    private fun AppTestScope.volumeSliderCount(): Int {
        waitForIdle()
        return onAllNodes(hasContentDescription(string(Res.string.metronome_volume)), useUnmergedTree = true).fetchSemanticsNodes().size
    }
}

/** How long the Preferences sheet may take to come up over the Backing screen. */
private const val SHEET_TIMEOUT_MILLIS = 10_000L
