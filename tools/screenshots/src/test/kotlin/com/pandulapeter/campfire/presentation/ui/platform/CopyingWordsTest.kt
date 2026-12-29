/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextRange
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlin.test.Test

/** What is copied and cut from a field that draws more than it holds, on a clipboard of the test's own rather than the machine's. */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
internal class CopyingWordsTest {

    @Test
    fun `copying and cutting take the words held rather than those drawn`() = runComposeUiTest {
        val clipboard = OwnClipboard()
        val state = TextFieldState("the sea")
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                CopyingWords(
                    drawing = OutputTransformation { insert(3, "[Am]") },
                    selectedWords = { asCharSequence().substring(selection.min, selection.max) },
                ) { modifier, drawing -> BasicTextField(modifier = modifier, state = state, outputTransformation = drawing) }
            }
        }
        val field = onNode(hasSetTextAction())
        field.requestFocus()
        listOf(SemanticsActions.CopyText, SemanticsActions.CutText).forEach { action ->
            clipboard.nativeClipboard.setContents(StringSelection(""), null)
            field.performTextInputSelection(TextRange(2, 5))
            field.performSemanticsAction(action)
            // Written on another thread, which being idle says nothing of.
            waitUntil("the words are copied", timeoutMillis = 10_000) { clipboard.nativeClipboard.getData(DataFlavor.stringFlavor) == "e s" }
        }
        waitUntil("the words are cut", timeoutMillis = 10_000) { state.text.toString() == "thea" }
    }

    private class OwnClipboard : Clipboard {
        @Suppress("OVERRIDE_DEPRECATION")
        override val nativeClipboard = java.awt.datatransfer.Clipboard("test")

        override suspend fun getClipEntry(): ClipEntry? = nativeClipboard.getContents(null)?.let(::ClipEntry)

        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    }
}
