/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import platform.CoreHaptics.CHHapticEngine
import kotlin.test.Test
import kotlin.test.assertEquals

/** The simulator, whatever device it stands for, has no haptics: what an iPad answers. */
@OptIn(ExperimentalTestApi::class)
internal class BeatHapticsTest {

    @Test
    fun `beat haptics are offered only where the device has them`() = runComposeUiTest {
        var haptics: BeatHaptics? = null
        setContent { haptics = rememberBeatHaptics() }
        waitForIdle()
        assertEquals(CHHapticEngine.capabilitiesForHardware().supportsHaptics, haptics != null)
    }
}
