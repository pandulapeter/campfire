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

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class LabeledControlRowReflowTest {

    @Test
    fun `the controls come back beside the label once the text size that put them under it is gone`() = runComposeUiTest {
        var fontScale by mutableStateOf(1f)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = fontScale)) {
                LabeledControlRow(
                    modifier = Modifier.width(200.dp),
                    label = { BasicText("Transposition") },
                    controls = { Spacer(modifier = Modifier.size(80.dp, 40.dp).testTag(CONTROLS)) },
                )
            }
        }
        val isBeside = listOf(1f, 3f, 1f).map { scale ->
            fontScale = scale
            waitForIdle()
            onNodeWithTag(CONTROLS).fetchSemanticsNode().positionInRoot.y == 0f
        }
        assertEquals(listOf(true, false, true), isBeside)
    }

    private companion object {
        const val CONTROLS = "controls"
    }
}
