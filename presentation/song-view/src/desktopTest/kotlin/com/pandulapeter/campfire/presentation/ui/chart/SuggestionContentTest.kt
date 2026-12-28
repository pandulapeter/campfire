/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import kotlin.test.Test
import kotlin.test.assertEquals

/** A suggestion's content laid out for real, at every width a column of a song may give its card. */
internal class SuggestionContentTest {

    init {
        registerComposeUiRuntime()
    }

    @Test
    fun `a suggestion is as tall as it says it will be at every width`() {
        val failures = mutableListOf<String>()
        TEXTS.forEach { text ->
            listOf(null, "Not now", "Never offer this for any song again").forEach { dismiss ->
                val scene = ImageComposeScene(width = 1_000, height = 1_000, density = Density(1f)) {
                    MaterialTheme {
                        WIDTHS.forEach { width ->
                            Layout(
                                content = {
                                    SuggestionContent(
                                        modifier = Modifier,
                                        text = text,
                                        textColor = Color.Black,
                                        action = "Edit",
                                        onAction = {},
                                        dismiss = dismiss,
                                        onDismiss = {},
                                        textInset = SUGGESTION_TEXT_INSET,
                                    )
                                },
                            ) { measurables, _ ->
                                val promised = measurables.single().maxIntrinsicHeight(width)
                                val taken = measurables.single().measure(Constraints.fixedWidth(width)).height
                                if (promised != taken) failures += "$dismiss at $width: $promised promised, $taken taken"
                                layout(0, 0) {}
                            }
                        }
                    }
                }
                try {
                    scene.render()
                } finally {
                    scene.close()
                }
            }
        }
        assertEquals(emptyList(), failures)
    }

    private companion object {
        val WIDTHS = 200..640 step 3
        val TEXTS = listOf(
            "Short words.",
            "Campfire can play a backing for this song, made from its chords. The editor adds it.",
        )
    }
}
