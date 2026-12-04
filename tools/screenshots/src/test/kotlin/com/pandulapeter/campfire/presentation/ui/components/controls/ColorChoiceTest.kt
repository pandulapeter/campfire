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

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class ColorChoiceTest {

    @Test
    fun `a choice as wide as five colors has five in a row at every density`() {
        listOf(0.85f, 1f, 1.0625f, 1.275f, 1.7f, 2.625f).forEach { density ->
            runComposeUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(density)) {
                        ColorChoice(
                            modifier = Modifier.width(colorChoiceWidth(5)),
                            options = List(15) { ColorChoiceOption(value = it, color = Color.Red, contentColor = Color.White, label = "$it") },
                            selected = 0,
                            onSelected = {},
                        )
                    }
                }
                val tops = List(15) { onNodeWithContentDescription("$it").fetchSemanticsNode().positionInRoot.y }
                assertEquals(List(3) { 5 }, tops.groupBy { it }.values.map { it.size }, "At a density of $density.")
            }
        }
    }
}
