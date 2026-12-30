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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** What a mouse on the editor's bar does to the text being typed: what the button says, and nothing to the caret. */
@OptIn(ExperimentalTestApi::class)
internal class EditorBarFocusTest {

    private val field = hasSetTextAction() and SemanticsMatcher("is the song") { TITLE in it.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty() }

    @Test
    fun `undo and redo and a transpose step and Save pressed with the mouse leave the typing where it was`() = runEditorTest {
        press(string(Res.string.song_editor_undo))
        press(string(Res.string.song_editor_redo))
        press(string(Res.string.song_editor_transpose_text_up))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { "[F]Paper boat" in fieldText() }
        // A stepper holding the focus would take the Space for another press.
        onNode(field).performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()
        assertTrue("[F]Paper boat" in fieldText(), fieldText())
        press(string(Res.string.save))
        waitForLibrary { "[F]Paper boat" in File(library, SONG_PATH).readText() }
        waitForIdle()
        onNode(field).assertIsFocused()
        onNode(field).performTextInput("more")
        assertTrue("wordsmore" in fieldText().replace(" ", ""), fieldText())
    }

    @Test
    fun `Tab reaches the bar’s buttons while the song is not typed in`() = runEditorTest {
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitForIdle()
        val undo = hasContentDescription(string(Res.string.song_editor_undo)) and isFocused()
        repeat(MAX_TABS) {
            if (onAllNodes(undo).fetchSemanticsNodes().isEmpty()) onNode(isRoot()).performKeyInput { pressKey(Key.Tab) }
        }
        onNode(undo).assertExists("Tab never came to Undo.")
    }

    @Test
    fun `Shift + Tab reaches the bar’s buttons from the song typed in`() = runEditorTest {
        val undo = hasContentDescription(string(Res.string.song_editor_undo)) and isFocused()
        onNode(field).assertIsFocused()
        repeat(MAX_TABS) {
            if (onAllNodes(undo).fetchSemanticsNodes().isEmpty()) onNode(isRoot()).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        }
        onNode(undo).assertExists("Shift + Tab never came to Undo.")
    }

    private fun AppTestScope.press(label: String) {
        val button = hasContentDescription(label) and hasClickAction() and isEnabled()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(button).fetchSemanticsNodes().isNotEmpty() }
        onNode(button).performMouseInput { click() }
        waitForIdle()
        onNode(field).assertIsFocused()
    }

    private fun AppTestScope.fieldText() = onNode(field).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    /** Opens the song's Text pane with something typed at its end. */
    private fun runEditorTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performClick()
        onNode(field).performTextInputSelection(TextRange(fieldText().length))
        onNode(field).performTextInput("words")
        waitForIdle()
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val MAX_TABS = 20
        const val TITLE = "Campfire bar focus test"
        const val SONG_PATH = "songs/campfire_tests-editor_bar_focus.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[E]Paper boat\n{end_of_verse}\n"
    }
}
