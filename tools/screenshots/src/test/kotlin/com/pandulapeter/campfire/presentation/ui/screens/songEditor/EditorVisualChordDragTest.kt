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
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/** A chord being dragged along a line of the editor's Visual pane is let go where the line changes under it. */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualChordDragTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `an Undo that takes away the chord being dragged lets it go`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisual()
        val line = hasContentDescription(VERSE_LINE)
        // A second chord is added over the second word.
        onNode(line).performTouchInput { click(Offset(ADDED_AT, CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.visual_add_chord)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        tap(pickerChord("C") and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val twoChords = SemanticsMatcher("two chords") { node -> node.config.toString().count { it == '[' } >= 2 && "Paper" in node.config.toString() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(twoChords).fetchSemanticsNodes().isNotEmpty() }

        // It is lifted and held, and Undo takes it away meanwhile.
        onNode(twoChords).performTouchInput {
            down(Offset(ADDED_AT + 2f, CHORD_INSET))
            (1..DRAG_STEPS).forEach { step -> moveTo(Offset(ADDED_AT + 2f + DRAG_DISTANCE * step / DRAG_STEPS, CHORD_INSET)) }
        }
        waitForIdle()
        onAllNodes(isRoot()).fetchSemanticsNodes().indices.forEach { root ->
            onAllNodes(isRoot())[root].performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(line).fetchSemanticsNodes().isNotEmpty() }
        onNode(line).performTouchInput { up() }
        waitForIdle()
        onNode(line).assertExists("The line was moved by a drop after Undo took its chord away.")
    }

    @Test
    fun `a chord dragged in a right-to-left interface stays under the finger`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
    ) {
        openVisual()
        val line = hasContentDescription(VERSE_LINE)
        onNode(line).performTouchInput {
            down(Offset(CHORD_INSET, CHORD_INSET))
            (1..DRAG_STEPS).forEach { step -> moveTo(Offset(CHORD_INSET + DRAG_DISTANCE * step / DRAG_STEPS, CHORD_INSET)) }
        }
        waitForIdle()
        val row = onNode(line).fetchSemanticsNode().boundsInRoot
        // The song's key is a G too, above the line.
        val chord = onAllNodes(hasText("G"), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.single { it.overlaps(row) }
        assertEquals(DRAG_DISTANCE, chord.left - row.left, absoluteTolerance = CHORD_INSET)
        onNode(line).performTouchInput { up() }
    }

    /** Its first edit writes a continued line on one line, so that every line under it goes one up in the text. */
    @Test
    fun `a chord of a continued line dragged while a line under it is typed into leaves no letter in another line`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to CONTINUED_SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openVisual()
        onNode(hasContentDescription("Second line")).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasContentDescription(CONTINUED_LINE)).performTouchInput {
            down(Offset(CHORD_INSET, CHORD_INSET))
            (1..DRAG_STEPS).forEach { step -> moveTo(Offset(CHORD_INSET + DRAG_DISTANCE * step / DRAG_STEPS, CHORD_INSET)) }
            up()
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(CONTINUED_LINE)).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        if (onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty()) onNode(hasSetTextAction() and isFocused()).performTextInput("x")
        onNode(hasContentDescription("Third line")).assertExists("A letter typed into the second line went into the third.")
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
        const val CHORD_INSET = 4f

        /** Over the verse's second word, well inside its words at any font. */
        const val ADDED_AT = 60f
        const val DRAG_DISTANCE = 40f
        const val DRAG_STEPS = 10
        const val TITLE = "Campfire visual chord drag test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_chord_drag.cho"
        const val VERSE_LINE = "[G]Paper boat on the river"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $VERSE_LINE
            {end_of_verse}

        """.trimIndent()
        const val CONTINUED_LINE = VERSE_LINE
        const val CONTINUED_SONG = "{title: $TITLE}\n\n{start_of_verse}\n[G]Paper boat \\\non the river\nSecond line\nThird line\n{end_of_verse}\n"
    }
}
