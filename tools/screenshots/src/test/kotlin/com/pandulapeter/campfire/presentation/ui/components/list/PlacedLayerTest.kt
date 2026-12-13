/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class PlacedLayerTest {

    /**
     * A list's sticky header among the cards a filter slides to their places: the grid writes its new layout while it is
     * measured, the cards' layers read it, and the header's works a derived state out from it in that same pass.
     */
    @Test
    fun `a layer fed by a derived state keeps none of the translation of a layer that slides beside it`() = runComposeUiTest {
        val slide = mutableFloatStateOf(0f)
        val source = mutableIntStateOf(1)
        val opacity = derivedStateOf { if (source.intValue > 0) 1f else 0f }
        setContent {
            Box {
                BasicText(text = "Sliding", modifier = Modifier.graphicsLayer { translationY = slide.floatValue })
                // Changes what both layers have read after the sliding one was placed and before the still one is, as a grid
                // does with its layout: the change is still to be announced when the still layer's value is worked out again.
                Box(
                    modifier = Modifier.layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            slide.floatValue = SLIDE
                            source.intValue = 2
                            placeable.place(0, 0)
                        }
                    },
                )
                BasicText(text = "Still", modifier = Modifier.placedLayer(read = { opacity.value }) { alpha = it })
            }
        }
        waitForIdle()
        assertEquals(SLIDE, onNodeWithText("Sliding").fetchSemanticsNode().boundsInRoot.top, "The sliding text did not slide.")
        assertEquals(0f, onNodeWithText("Still").fetchSemanticsNode().boundsInRoot.top, "The still text took the sliding one's translation.")
    }
}

private const val SLIDE = 100f
