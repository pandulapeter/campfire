/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.presentation.ui.theme.CampfireTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class SongLyricsWidthTest {

    /** As a phone turned upright has it for one pass: no longer read sideways, still measured as the scroll across had it, its page on its way to its width. */
    @Test
    fun `a song handed no width takes the one its page has now`() = runComposeUiTest {
        var width = 0
        setContent {
            CampfireTheme(uiMode = null, themeColor = null, accentColor = null, backgroundWarmth = 0) { _, _, _ ->
                val labels = rememberDefaultSectionLabels()
                val model = remember {
                    val song = ChordProParser.parse((1..12).joinToString("\n\n") { "{start_of_verse}\n[G]Paper boat on the [C]river going down $it\n{end_of_verse}" })
                    prepareSongLyrics(
                        song = song,
                        standardSong = song,
                        shouldShowChords = true,
                        labels = labels,
                        chordTuning = ChordTuning.GUITAR,
                        notation = ChordNotation.STANDARD,
                        searchesShapes = true,
                    )
                }
                Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    SongLyrics(
                        modifier = Modifier.onSizeChanged { width = it.width },
                        model = model,
                        availableWidth = 360.dp,
                        availableHeight = 600.dp,
                        extraWidth = 40.dp,
                        canCutSections = true,
                    )
                }
            }
        }
        waitForIdle()
        assertEquals(with(density) { 320.dp.roundToPx() }, width)
    }
}
