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

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard

/**
 * Draws [field], a text field that draws more than the words it holds ([drawing], handed to it as its output
 * transformation, with the [modifier] it has to take), so that copying or cutting puts [selectedWords] of the field's own text on the clipboard: Compose copies
 * what a field draws (`TextFieldSelectionState.copyWithResult`), and what the drawing added would be pasted as if it had
 * been written.
 */
@Composable
fun CopyingWords(
    modifier: Modifier = Modifier,
    drawing: OutputTransformation,
    selectedWords: TextFieldBuffer.() -> String,
    field: @Composable (modifier: Modifier, drawing: OutputTransformation) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val currentSelectedWords by rememberUpdatedState(selectedWords)
    val selected = remember(drawing) { SelectedWords(drawing) { currentSelectedWords() } }
    val wordsClipboard = remember(clipboard, selected) { if (IS_CLIPBOARD_REPLACEABLE) WordsClipboard(clipboard) { selected.words } else clipboard }
    CompositionLocalProvider(LocalClipboard provides wordsClipboard) {
        field(modifier.onFocusChanged { selected.isFocused = it.isFocused }, selected)
    }
    CopyEventsEffect { selected.words.takeIf { selected.isFocused } }
}

/**
 * The [drawing] of a field that notes [wordsOf] its last selection as [words]. Copying lets go of the selection and cutting
 * of the words before either reaches the clipboard, but a field draws its text again for every selection before it copies
 * any of it, so what is copied is what was noted last.
 */
private class SelectedWords(private val drawing: OutputTransformation, private val wordsOf: TextFieldBuffer.() -> String) : OutputTransformation {

    var words: String? = null
        private set

    var isFocused = false

    override fun TextFieldBuffer.transformOutput() {
        if (!selection.collapsed) words = wordsOf()
        with(drawing) { transformOutput() }
    }
}

/** The platform's clipboard, given the [words] of the field in place of what the field drew of them. */
private class WordsClipboard(private val clipboard: Clipboard, private val words: () -> String?) : Clipboard by clipboard {

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        val words = words()
        if (clipEntry == null || words == null) {
            clipboard.setClipEntry(clipEntry)
        } else {
            val _ = clipboard.copyText(words)
        }
    }
}

/**
 * Whether a text field takes a [LocalClipboard] that is not the platform's own: Android's casts it to that as the text
 * toolbar opens, and throws.
 */
internal expect val IS_CLIPBOARD_REPLACEABLE: Boolean

/**
 * Whether [copied] can be what a field drew of [words], which only ever adds to them: something else copied meanwhile is
 * left as it is, and so are the words themselves.
 */
internal fun isDrawnOf(words: String, copied: String): Boolean {
    if (copied.length <= words.length) return false
    var found = 0
    copied.forEach { if (found < words.length && it == words[found]) found++ }
    return found == words.length
}

/**
 * Puts [words] in the place of what a field copied past [LocalClipboard]: into the copy and cut events a browser sends, and
 * on Android's clipboard once the field has written to it; null, as another field is copied from, leaves it as it is.
 */
@Composable
internal expect fun CopyEventsEffect(words: () -> String?)
