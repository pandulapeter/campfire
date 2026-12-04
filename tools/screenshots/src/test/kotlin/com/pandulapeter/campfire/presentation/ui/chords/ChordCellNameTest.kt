/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class ChordCellNameTest {

    @Test
    fun `the longest chord names of the Chords tab are whole in its narrowest cell at twice the text size`() {
        val cut = NAMES.filterNot { name ->
            var isWhole = false
            runComposeUiTest {
                setContent {
                    CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                        ChordCellName(modifier = Modifier.width(chordCellMinWidth(ChordInstrument.GUITAR)), name = name)
                    }
                }
                isWhole = onNodeWithText(name).fetchSemanticsNode().textLayout.isWhole
            }
            isWhole
        }
        assertEquals(emptyList(), cut)
    }

    private companion object {
        val NAMES = listOf("Csus4", "C♯sus4", "C♯7sus4", "C♯maj7", "C♯m7♭5", "C♯mmaj9", "C♯maj7♯5", "C♯maj13", "B♭madd9")
    }
}
