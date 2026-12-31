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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorFieldSaverTest {

    private fun saver(isSettled: (String, Int?, Boolean) -> Boolean = { _, _, _ -> false }, recovered: (savedMark: Int?) -> TextFieldState?) = EditorFieldSaver(
        retain = {},
        retained = { null },
        recovered = recovered,
        draftMark = { MARK },
        isUnsaved = { it != "untouched" },
        isSettled = isSettled,
        fileText = { "file" },
    )

    @Test
    fun `a long document restored without its text takes the recovered draft`() {
        val field = saver(recovered = { TextFieldState("draft") }).restore(listOf(true))
        assertEquals("draft", field.textFieldState.text.toString())
        assertFalse(field.isDraftLost)
    }

    @Test
    fun `a long document with no recovered draft opens on the file and says the draft is lost`() {
        val field = saver(recovered = { null }).restore(listOf(true))
        assertEquals("file", field.textFieldState.text.toString())
        assertTrue(field.isDraftLost)
    }

    @Test
    fun `a short document restores its own text and caret over the draft it was saved beside`() {
        val field = saver(recovered = { mark -> TextFieldState("draft").takeIf { mark != MARK } }).restore(listOf("short", 1, 2, MARK))
        assertEquals("short", field.textFieldState.text.toString())
        assertEquals(TextRange(1, 2), field.textFieldState.selection)
        assertFalse(field.isDraftLost)
    }

    @Test
    fun `a short document takes the draft written after it was saved with its caret where it was or at the end`() {
        val saver = saver(recovered = { mark -> TextFieldState("new").takeIf { mark != MARK } })
        assertEquals("new", saver.restore(listOf("older text", 1, 2, MARK + 1)).textFieldState.text.toString())
        assertEquals(TextRange(1, 2), saver.restore(listOf("older text", 1, 2, MARK + 1)).textFieldState.selection)
        assertEquals(TextRange(3), saver.restore(listOf("older text", 9, 9, MARK + 1)).textFieldState.selection)
    }

    @Test
    fun `a short document saved or discarded after its state was opens on the file`() {
        val field = saver(isSettled = { text, mark, wasUnsaved -> wasUnsaved && text == "short" && mark == MARK }, recovered = { null }).restore(listOf("short", 1, 9, MARK))
        assertEquals("file", field.textFieldState.text.toString())
        assertEquals(TextRange(1, 4), field.textFieldState.selection)
        assertFalse(field.isDraftLost)
    }

    @Test
    fun `a short document nothing was typed in as its state was saved opens on the file`() {
        val saver = saver(isSettled = { _, _, wasUnsaved -> !wasUnsaved }, recovered = { null })
        val texts = listOf("untouched", "typed").map { text ->
            saver.restore(with(saver) { SaverScope { true }.save(EditorField(TextFieldState(text))) }).textFieldState.text.toString()
        }
        assertEquals(listOf("file", "typed"), texts)
    }

    private companion object {
        const val MARK = 7
    }
}
