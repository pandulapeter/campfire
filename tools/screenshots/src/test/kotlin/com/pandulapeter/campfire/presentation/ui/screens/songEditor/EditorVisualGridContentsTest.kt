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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A part holding a grid on the editor's Visual pane draws what else it holds under its bars, its lines typed into in place. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualGridContentsTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `words typed into a line of a part holding a grid land in the file under its bars`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        assertDrawn(hasText(COMMENT) and hasClickAction())
        assertDrawn(hasContentDescription(GRID_LINE))
        onNode(hasContentDescription(GRID_LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        val typedField = hasSetTextAction() and isFocused() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        onNode(typedField).performTextInput("Big ")
        assertDrawn(hasContentDescription("Big $GRID_LINE"))
        onNode(typedField).performKeyInput { pressKey(Key.Escape) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isEmpty() }
        val file = File(library, SONG_PATH)
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { file.readText() != SONG }
        val written = file.readText().lines()
        val gridEnd = written.indexOf("{end_of_grid}")
        assertTrue(BARS in written, written.joinToString("\n"))
        assertTrue(written[gridEnd + 1].startsWith("Big ") && "Hum along" in written[gridEnd + 1], written.joinToString("\n"))
        assertEquals("{comment: $COMMENT}", written[gridEnd + 2])
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 4f
        const val TITLE = "Campfire visual grid contents test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_grid_contents.cho"
        const val BARS = "| G . . . | C . . . |"
        const val GRID_LINE = "[G]Hum along with the bars"
        const val COMMENT = "Twice through"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" +
            "{start_of_grid: Solo}\n$BARS\n{end_of_grid}\n$GRID_LINE\n{comment: $COMMENT}\n\n" +
            "{start_of_verse}\n[G]Paper boat on the river\n{end_of_verse}\n"
    }
}
