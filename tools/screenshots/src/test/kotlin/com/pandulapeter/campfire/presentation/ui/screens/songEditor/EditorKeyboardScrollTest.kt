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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The on-screen keyboard coming up over the editor's Text pane, a caret placed in a long song scrolled to its middle:
 * the text moves only as far as the caret needs, never by itself.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorKeyboardScrollTest {

    @Test
    fun `the keyboard coming up under the caret leaves the text where it was`() = runKeyboardTest {
        val line = topLine() + 3
        moveCaretTo(songText().indexOf("Line $line\n"))
        val topBefore = topLine()
        val intoBefore = topLineHidden()
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        // The leading tightens as the keyboard leaves the phone a short window, so the top line keeps the same share of
        // itself hidden over the top, not the same pixels.
        assertEquals(topBefore, topLine(), "The top line changed as the keyboard came up.")
        assertTrue(abs(topLineHidden() - intoBefore) < 0.05f, "The top line went from $intoBefore to ${topLineHidden()} of its own height out of view.")
    }

    @Test
    fun `a caret the keyboard comes up over ends just above it`() = runKeyboardTest {
        val keyboardTop = TestWindow.PHONE.height.value - KEYBOARD_HEIGHT.value
        val line = (topLine()..60).first { lineBottom(it) > keyboardTop + 40f && lineBottom(it) < fieldBottom() - 40f }
        moveCaretTo(songText().indexOf("Line $line\n"))
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        val bottom = caretBottom()
        assertTrue(bottom <= keyboardTop + 1f, "The caret ends at $bottom, behind the keyboard from $keyboardTop.")
        // Brought into view, not scrolled past: the line ends within a few lines' height above the keyboard.
        assertTrue(bottom > keyboardTop - 4 * LINE_HEIGHT, "The caret ends at $bottom, far above the keyboard's $keyboardTop.")
    }

    private fun runKeyboardTest(test: AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf("songs/$FILE.cho" to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        // To the middle of the song, the way a reader scrolls there: the caret at the end, then back up to a line.
        moveCaretTo(songText().length)
        moveCaretTo(songText().indexOf("Line 25\n"))
        test()
    }

    private fun AppTestScope.songText() = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun AppTestScope.moveCaretTo(offset: Int) {
        onNode(hasSetTextAction()).performTextInputSelection(TextRange(offset))
        waitForIdle()
    }

    /** The share of the line above [topLine], the one the viewport's top edge cuts, that is out of view. */
    private fun AppTestScope.topLineHidden(): Float {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode()
        val layout = textLayout(hasSetTextAction())
        val scrolled = field.boundsInRoot.top - field.positionInRoot.y
        val line = layout.getLineForVerticalPosition(scrolled)
        return (scrolled - layout.getLineTop(line)) / (layout.getLineBottom(line) - layout.getLineTop(line))
    }

    private fun AppTestScope.fieldBottom() = onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.bottom

    /** The bottom of the line reading "Line [number]", on the screen. */
    private fun AppTestScope.lineBottom(number: Int): Float {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode()
        val layout = textLayout(hasSetTextAction())
        return layout.getLineBottom(layout.getLineForOffset(songText().indexOf("Line $number\n"))) + field.positionInRoot.y
    }

    /** The number of the first "Line" wholly on the screen. */
    private fun AppTestScope.topLine(): Int {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode()
        val layout = textLayout(hasSetTextAction())
        return (1..60).first { layout.getLineTop(layout.getLineForOffset(songText().indexOf("Line $it\n"))) + field.positionInRoot.y >= field.boundsInRoot.top }
    }

    private fun AppTestScope.caretBottom() = onNode(hasSetTextAction()).fetchSemanticsNode().let { field ->
        textLayout(hasSetTextAction()).getCursorRect(field.config[SemanticsProperties.TextSelectionRange].end).translate(field.positionInRoot).bottom
    }

    private companion object {
        const val FILE = "campfire_tests-a_song_of_many_lines"
        const val TITLE = "A Song of Many Lines"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n" + (1..61).joinToString("\n") { "Line $it" }

        /** Generously more than one of the field's lines, in pixels: the window's density is one. */
        const val LINE_HEIGHT = 30f
    }
}
