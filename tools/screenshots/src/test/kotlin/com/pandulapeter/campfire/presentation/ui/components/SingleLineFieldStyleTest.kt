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

import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class SingleLineFieldStyleTest {

    @Test
    fun `a single-line field keeps its height as its first character is typed at every density`() {
        listOf(1f, 1.5f, 2f, 2.625f, 3f).forEach { density ->
            var value by mutableStateOf("")
            runComposeUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(density)) {
                        // The theme's text style is what has a line height, which only an empty line overshoots.
                        CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                            AddressTextField(
                                modifier = Modifier.testTag(FIELD),
                                value = value,
                                onValueChange = { value = it },
                                label = { BasicText("Address") },
                                trailingIcon = null,
                                imeAction = ImeAction.Done,
                                keyboardActions = KeyboardActions(),
                            )
                        }
                    }
                }
                onNodeWithTag(FIELD).performClick()
                waitForIdle()
                val empty = onNodeWithTag(FIELD).fetchSemanticsNode().size.height
                value = "https://example.com"
                waitForIdle()
                assertEquals(empty, onNodeWithTag(FIELD).fetchSemanticsNode().size.height, "At a density of $density.")
            }
        }
    }
}

private const val FIELD = "field"
