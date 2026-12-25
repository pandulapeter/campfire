/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class TimeSignaturePickerTest {

    @Test
    fun `the beats stand left of the note they count in a layout read from the right`() = runComposeUiTest {
        setContent {
            CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TimeSignaturePicker(timeSignature = TimeSignature(beats = 11, unit = 16), onChange = {})
                }
            }
        }
        val (beats, unit) = listOf("11", "16").map { onNode(hasText(it), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        assertTrue(beats.right < unit.left, "The beats are at $beats and the note at $unit.")
    }
}
