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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * With the reader's chords inline, the editor's Visual pane draws them among the words, where they are selected and dragged,
 * and what is typed goes on the side of a chord the caret is on.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualInlineChordsTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a chord among the words opens its sheet and the words beside it are typed into`() = runInlineTest {
        val line = hasContentDescription(VERSE_LINE)
        onNode(line).performTouchInput { click(Offset(CHORD_INSET, height / 2f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        onNode(line).performTouchInput { click(Offset(IN_WORDS, height / 2f)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        val field = onNode(hasSetTextAction() and isFocused())
        // Past what stands before the words, and past the chord.
        field.performTextInputSelection(TextRange(2))
        field.performTextInput("Big ")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription("[G]Big Paper boat on the river")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a chord dragged among the words lands where it is dropped`() = runInlineTest {
        val line = hasContentDescription(VERSE_LINE)
        onNode(line).performTouchInput {
            down(Offset(CHORD_INSET, height / 2f))
            (1..DRAG_STEPS).forEach { step -> moveTo(Offset(CHORD_INSET + DRAG_DISTANCE * step / DRAG_STEPS, height / 2f)) }
            up()
        }
        waitForIdle()
        val moved = SemanticsMatcher("a chord inside the line") { node -> Regex("Paper.*\\[G].*river").containsMatchIn(node.config.toString()) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(moved).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(line).fetchSemanticsNodes().isEmpty(), "The chord is still where it was dragged from.")
    }

    private fun runInlineTest(test: suspend AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
    ) {
        viewModel.preferencesController.setChordsShownInline(true)
        openVisual()
        test()
    }

    private fun AppTestScope.openVisual() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val CHORD_INSET = 8f

        /** Well inside the line's words at any font. */
        const val IN_WORDS = 90f
        const val DRAG_DISTANCE = 120f
        const val DRAG_STEPS = 10
        const val TITLE = "Campfire visual inline chords test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_inline_chords.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $VERSE_LINE
            {end_of_verse}

        """.trimIndent()
    }
}
