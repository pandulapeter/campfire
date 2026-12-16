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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.data.model.preferences.MelodyVoice
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_drums
import com.pandulapeter.campfire.presentation.resources.backing_melody
import com.pandulapeter.campfire.presentation.resources.backing_organ
import com.pandulapeter.campfire.presentation.resources.metronome_volume
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch
import com.pandulapeter.campfire.presentation.resources.tuner_reference_pitch_increase
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsTab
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
 * The Preferences' Backing page: the reference pitch set there is the tuner's own, and a kind of instrument switched off
 * takes its volume slider with it, keeping the volume for when it is switched on again.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingPageTest {

    @Test
    fun `a reference pitch raised on the Backing page is the one the tuner reads`() = runAppTest {
        openSettingsTab(string(Res.string.backing))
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
        openSettingsTab(string(Res.string.backing))
        val drums = hasText(string(Res.string.backing_drums)) and isToggleable()
        onNode(drums).performScrollTo()
        val sliders = volumeSliderCount()

        tap(drums)
        assertEquals(sliders - 1, volumeSliderCount(), "The switched off kind’s volume slider is still there.")
        waitForLibrary { storedDrums()?.get("isMuted")?.jsonPrimitive?.boolean == true }

        tap(drums)
        assertEquals(sliders, volumeSliderCount(), "The switched on kind’s volume slider did not come back.")
        // A channel back at its defaults, full volume and heard, is stored as no channel at all.
        waitForLibrary { storedDrums()?.get("isMuted")?.jsonPrimitive?.boolean != true }
    }

    @Test
    fun `the voice picked for a tune’s melody is kept and goes with the melody switched off`() = runAppTest {
        openSettingsTab(string(Res.string.backing))
        val organ = hasText(string(Res.string.backing_organ)) and isSelectable()
        onNode(organ).performScrollTo()
        tap(organ)
        waitForLibrary { storedPreferences()["backingMelodyVoice"]?.jsonPrimitive?.content == MelodyVoice.ORGAN.id }
        onNode(organ).assertIsSelected()

        tap(hasText(string(Res.string.backing_melody)) and isToggleable())
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(organ).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.storedDrums() = storedPreferences()["backingMixer"]?.jsonObject?.get(BackingMixKind.DRUMS.id)?.jsonObject

    private fun AppTestScope.volumeSliderCount(): Int {
        waitForIdle()
        return onAllNodes(hasContentDescription(string(Res.string.metronome_volume)), useUnmergedTree = true).fetchSemanticsNodes().size
    }
}
