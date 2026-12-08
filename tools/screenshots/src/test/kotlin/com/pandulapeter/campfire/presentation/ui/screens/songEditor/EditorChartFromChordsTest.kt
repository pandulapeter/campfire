/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chart_from_chords
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_grid
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Grid menu's Chart from chords: a grid of the chords of the section at the caret, written after it, the file untouched. */
@OptIn(ExperimentalTestApi::class)
internal class EditorChartFromChordsTest {

    @Test
    fun `Chart from chords writes a grid of the section at the caret after it and leaves the file to Save`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { fieldText().contains(TITLE) }
        onNode(hasSetTextAction()).performTextInputSelection(TextRange(fieldText().indexOf("again")))
        waitForIdle()
        val grid = string(Res.string.song_editor_section_grid)
        onNode(hasText(grid) and hasClickAction() and !hasAnyAncestor(isPopup())).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        tap(hasText(string(Res.string.chart_from_chords)) and hasClickAction() and hasAnyAncestor(isPopup()))
        val chorus = string(Res.string.song_editor_section_chorus)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { "{start_of_grid: $chorus}" in fieldText() }
        val text = fieldText()
        assertTrue("{end_of_chorus}\n\n{start_of_grid: $chorus}\n| G | C |\n| C | D |\n{end_of_grid}\n" in text, text)
        assertEquals(SONG, File(library, SONG_PATH).readText())
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire chart test"
        const val SONG_PATH = "songs/campfire_tests-chart_from_chords.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_chorus}
            [G]Sing it [C]loud
            [C]Sing it [D]again
            {end_of_chorus}

            [Em]Quiet now
        """.trimIndent() + "\n"
    }
}
