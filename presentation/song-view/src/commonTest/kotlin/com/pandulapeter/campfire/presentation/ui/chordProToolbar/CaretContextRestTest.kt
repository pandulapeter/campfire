/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CaretContextRestTest {

    private val places = MutableSharedFlow<Pair<CharSequence, Int>>()
    private val workedOut = mutableListOf<String>()

    private fun TestScope.collect() = backgroundScope.launch {
        caretContextsOf(places, restMillis = REST_MILLIS) { text, _ -> EditorCaretContext.Chord(listOf(text)).also { workedOut += text } }.collect {}
    }

    @Test
    fun `a run of keys typed is worked out once for the last of them after typing rests`() = runTest {
        collect()
        runCurrent()
        places.emit("[G" to 2)
        runCurrent()
        listOf("[G7", "[G7s", "[G7su").forEach { text ->
            places.emit(text to text.length)
            advanceTimeBy(KEY_GAP_MILLIS)
        }
        advanceTimeBy(200)
        runCurrent()
        assertEquals(listOf("[G", "[G7su"), workedOut)
    }

    @Test
    fun `a caret moved with the text unchanged is worked out at once`() = runTest {
        collect()
        runCurrent()
        places.emit("[G] [C]" to 1)
        runCurrent()
        places.emit("[G] [C]" to 5)
        runCurrent()
        assertEquals(listOf("[G] [C]", "[G] [C]"), workedOut)
    }

    @Test
    fun `the first place is worked out at once`() = runTest {
        collect()
        runCurrent()
        places.emit("[G" to 2)
        runCurrent()
        assertEquals(listOf("[G"), workedOut)
    }

    private companion object {
        const val REST_MILLIS = 120L
        const val KEY_GAP_MILLIS = 30L
    }
}
