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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.NativeTextInputContextMenuCustomAction
import androidx.compose.ui.platform.TextInputContainer
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.uikit.LocalTextInputContainer
import kotlin.test.Test
import kotlin.test.assertEquals

/** A word being composed when its field closes, with UIKit inserting it as the field's view resigns. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
internal class KeyboardLocalsTest {

    private val song = TextFieldState("Song ")
    private val other = TextFieldState()
    private val otherFocus = FocusRequester()
    private val container = ResigningContainer()
    private var isSongShown by mutableStateOf(true)

    @Test
    fun `a word being composed is written once as another field is selected`() = whileComposing {
        runOnIdle { otherFocus.requestFocus() }
        runOnIdle { container.resign(song) }
        assertEquals("Song shi", song.text.toString())
        assertEquals("", other.text.toString())
    }

    @Test
    fun `a word being composed is written once as its field is taken off the screen`() = whileComposing {
        isSongShown = false
        waitForIdle()
        assertEquals("Song shi", song.text.toString())
    }

    /** Runs [test] with the caret after a word the song's field is still composing. */
    private fun whileComposing(test: ComposeUiTest.() -> Unit) = runComposeUiTest {
        val songFocus = FocusRequester()
        setContent {
            CompositionLocalProvider(LocalTextInputContainer provides container) {
                CompositionLocalProvider(*keyboardLocals()) {
                    Column {
                        if (isSongShown) BasicTextField(state = song, modifier = Modifier.focusRequester(songFocus))
                        BasicTextField(state = other, modifier = Modifier.focusRequester(otherFocus))
                    }
                }
            }
        }
        runOnIdle { songFocus.requestFocus() }
        runOnIdle { container.compose(song, "shi") }
        assertEquals("Song shi", song.text.toString())
        test()
    }

    /** Inserts, as UIKit does, the word a field was composing when its view resigns: on its removal, or on [resign]. */
    private class ResigningContainer : TextInputContainer {

        private val words = mutableMapOf<TextFieldState, String>()
        private val delegates = mutableListOf<TextInputContainer.Delegate>()

        fun compose(field: TextFieldState, word: String) {
            words[field] = word
            field.edit { append(word) }
        }

        fun resign(field: TextFieldState) = delegates.filter { it.text == field.text.toString() }.forEach(::resign)

        private fun resign(delegate: TextInputContainer.Delegate) {
            words.entries.firstOrNull { it.key.text.toString() == delegate.text }?.let { (field, word) ->
                words.remove(field)
                delegate.insertText(word)
            }
        }

        override fun createTextInput(delegate: TextInputContainer.Delegate): TextInputContainer.Holder {
            delegates += delegate
            return object : TextInputContainer.Holder by NoHolder {
                override fun remove() = resign(delegate)
            }
        }

        override fun createSelectionContainer(delegate: TextInputContainer.Delegate) = NoHolder

        override fun activeSessionUsesNativeTextInput() = false
    }

    private object NoHolder : TextInputContainer.Holder {

        override fun setRect(rect: Rect) = Unit

        override fun remove() = Unit

        override fun showEditMenuAtRect(
            targetRect: Rect,
            copy: (() -> Unit)?,
            cut: (() -> Unit)?,
            paste: (() -> Unit)?,
            selectAll: (() -> Unit)?,
            customActions: List<NativeTextInputContextMenuCustomAction>?,
        ) = Unit

        override fun hideEditMenu() = Unit

        override fun updateNativeTextInputEditMenuState(
            copy: (() -> Unit)?,
            cut: (() -> Unit)?,
            paste: (() -> Unit)?,
            selectAll: (() -> Unit)?,
            customActions: List<NativeTextInputContextMenuCustomAction>?,
        ) = Unit

        override fun updateNativeTextInputTintColor(color: Color?) = Unit

        override fun usingNativeTextInput() = false
    }
}
