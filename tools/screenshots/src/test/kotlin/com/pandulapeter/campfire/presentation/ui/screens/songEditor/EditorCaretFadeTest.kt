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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.KEYBOARD_HEIGHT
import com.pandulapeter.campfire.screenshots.SystemChrome
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The line typed into on the editor's Text pane, on a phone whose navigation bar the song runs under: clear of the fade
 * over that bar with a hardware keyboard, and right above the on-screen one.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorCaretFadeTest {

    @Test
    fun `lines typed at the end of a long song stay above the fade over the navigation bar`() = runCaretTest {
        moveCaretTo(songText().length)
        repeat(3) { type("\n") }
        type("The end")
        assertCaretClearOfFade()
    }

    @Test
    fun `lines typed in the middle of a long song stay above the fade over the navigation bar`() = runCaretTest {
        moveCaretTo(songText().indexOf("Line 30"))
        repeat(12) { type("\n") }
        assertCaretClearOfFade()
    }

    @Test
    fun `a caret moved up to a line above the screen comes clear of the fade at the top`() = runCaretTest {
        moveCaretTo(songText().length)
        moveCaretTo(songText().indexOf("Line 30"))
        val top = caretTop()
        val fadeBottom = fieldTop() + FADE
        // The text layout places its lines at fractions of a pixel.
        assertTrue(top > fadeBottom - 1f, "The caret is at $top, under the fade that ends at $fadeBottom.")
    }

    @Test
    fun `with the on-screen keyboard up the line typed into ends right above it`() = runCaretTest {
        moveCaretTo(songText().indexOf("Line 30"))
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        repeat(20) { type("\n") }
        val keyboardTop = TestWindow.PHONE.height.value - KEYBOARD_HEIGHT.value
        val bottom = caretBottom()
        assertTrue(bottom <= keyboardTop, "The caret ends at $bottom, behind the keyboard from $keyboardTop.")
        assertTrue(bottom > keyboardTop - (bottom - caretTop()), "The caret ends at $bottom, a line or more above the keyboard's $keyboardTop.")
    }

    private fun runCaretTest(test: AppTestScope.() -> Unit) = runAppTest(
        window = TestWindow.PHONE,
        chrome = SystemChrome.IPhone,
        libraryFiles = mapOf("songs/$FILE.cho" to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        test()
    }

    private fun AppTestScope.songText() = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun AppTestScope.moveCaretTo(offset: Int) {
        onNode(hasSetTextAction()).performTextInputSelection(TextRange(offset))
        waitForIdle()
    }

    private fun AppTestScope.type(text: String) {
        onNode(hasSetTextAction()).performTextInput(text)
        waitForIdle()
    }

    private fun AppTestScope.caret() = onNode(hasSetTextAction()).fetchSemanticsNode().let { field ->
        textLayout(hasSetTextAction()).getCursorRect(field.config[SemanticsProperties.TextSelectionRange].end).translate(field.positionInRoot)
    }

    private fun AppTestScope.caretTop() = caret().top

    private fun AppTestScope.caretBottom() = caret().bottom

    private fun AppTestScope.fieldTop() = onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.top

    private fun AppTestScope.assertCaretClearOfFade() {
        val fadeTop = (TestWindow.PHONE.height - SystemChrome.IPhone.navigationBar).value - FADE
        assertTrue(caretBottom() <= fadeTop, "The caret ends at ${caretBottom()}, under the fade from $fadeTop down.")
    }

    private companion object {
        const val FILE = "campfire_tests-a_song_of_many_lines"
        const val TITLE = "A Song of Many Lines"
        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n" + (1..60).joinToString("\n") { "Line $it" }

        /** How far the fade reaches over the bar or under the field's top, in pixels: the window's density is one. */
        val FADE = 24.dp.value
    }
}
