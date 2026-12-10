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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_bass
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/** A chord picked in the editor's Visual pane keeps its sheet open in a song whose chords are spelled with ♯ and ♭. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualSpellingTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a root picked keeps the chord sheet open in a song spelled with sharp and flat signs`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_chart))).fetchSemanticsNodes().isNotEmpty() }
        // A song with chords and no grid is offered Chart from chords first.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val line = hasContentDescription(FIRST_LINE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(line).fetchSemanticsNodes().isNotEmpty() }
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, CHORD_INSET)) }
        tap(pickerChord("A") and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(FIRST_LINE.replace("[G]", "[A]"))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertTrue(onAllNodes(hasText(string(Res.string.backing_bar_bass)) and inSheet).fetchSemanticsNodes().isNotEmpty(), "The chord sheet closed after a pick.")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val TITLE = "Campfire visual spelling test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_spelling.cho"
        const val FIRST_LINE = "[G]Paper boat on the river"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $FIRST_LINE
            [F♯m]Lanterns on the [B♭]water
            {end_of_verse}

        """.trimIndent()
    }
}
