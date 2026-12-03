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

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class ChangeAnimationsTest {

    @Test
    fun `a card's tempo changes in the frame its key appears in front of it`() = runComposeUiTest {
        var key by mutableStateOf<String?>(null)
        var tempo by mutableStateOf("90")
        setContent {
            Row {
                Note(text = key, hasGapBefore = false)
                Note(text = tempo, hasGapBefore = key != null)
            }
        }
        waitForIdle()
        key = "C"
        tempo = "120"
        waitForIdle()
        onNodeWithText("C").assertExists()
        onNodeWithText("120").assertExists()
        onNodeWithText("90").assertDoesNotExist()
    }

    /** Nested as the notes of a song card's details line are. */
    @Composable
    private fun Note(
        text: String?,
        hasGapBefore: Boolean,
    ) = AnimatedContentOnChange(
        targetState = text,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { currentText ->
        if (currentText != null) {
            Row {
                AnimatedVisibilityOnChange(
                    visible = hasGapBefore,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    BasicText(" ")
                }
                BasicText(currentText)
            }
        }
    }
}
