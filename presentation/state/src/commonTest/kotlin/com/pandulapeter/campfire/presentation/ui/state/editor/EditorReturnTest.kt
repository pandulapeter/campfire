/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditorReturnTest {

    private val field = TextFieldState(initialText = "one\ntwo\nthree", initialSelection = TextRange(9))

    @Test
    fun `an editor left after a Save hands its caret line over once`() {
        val editorReturn = EditorReturn()
        editorReturn.onSaved("a.cho")
        editorReturn.onBackStackChanged(leftFileName = "a.cho", field = field, hasEditor = false)
        assertNull(editorReturn.take("b.cho"))
        assertEquals(2 to "one\ntwo\nthree", editorReturn.take("a.cho"))
        assertNull(editorReturn.take("a.cho"))
    }

    @Test
    fun `an editor left without a Save or with its changes discarded hands nothing over`() {
        val editorReturn = EditorReturn()
        editorReturn.onBackStackChanged(leftFileName = "a.cho", field = field, hasEditor = false)
        assertNull(editorReturn.take("a.cho"))
        editorReturn.onSaved("a.cho")
        editorReturn.onDiscarded()
        editorReturn.onBackStackChanged(leftFileName = "a.cho", field = field, hasEditor = false)
        assertNull(editorReturn.take("a.cho"))
    }

    @Test
    fun `a Save of an earlier editor counts for no later one and a line not taken goes with the next change`() {
        val editorReturn = EditorReturn()
        editorReturn.onSaved("a.cho")
        editorReturn.onBackStackChanged(leftFileName = null, field = null, hasEditor = false)
        editorReturn.onBackStackChanged(leftFileName = "a.cho", field = field, hasEditor = false)
        assertNull(editorReturn.take("a.cho"))
        editorReturn.onSaved("a.cho")
        editorReturn.onBackStackChanged(leftFileName = "a.cho", field = field, hasEditor = false)
        editorReturn.onBackStackChanged(leftFileName = null, field = null, hasEditor = false)
        assertNull(editorReturn.take("a.cho"))
    }
}
