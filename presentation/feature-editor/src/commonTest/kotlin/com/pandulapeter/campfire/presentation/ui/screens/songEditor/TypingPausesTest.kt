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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class TypingPausesTest {

    @Test
    fun `the opening text is read at once and a run of letters typed only once it pauses`() = runTest {
        val text = MutableStateFlow("")
        val read = mutableListOf<String>()
        val collecting = launch { text.collectOncePaused { read += it } }
        runCurrent()
        assertEquals(listOf(""), read)
        "abc".forEachIndexed { index, _ ->
            text.value = "abc".take(index + 1)
            advanceTimeBy(TYPING_PAUSE_MILLIS / 2)
        }
        assertEquals(listOf(""), read)
        advanceTimeBy(TYPING_PAUSE_MILLIS)
        assertEquals(listOf("", "abc"), read)
        collecting.cancel()
    }

    @Test
    fun `a value read at once is read without waiting for the typing to pause`() = runTest {
        val text = MutableStateFlow("")
        val read = mutableListOf<String>()
        val collecting = launch { text.collectOncePaused(isReadAtOnce = { it == "stepped" }) { read += it } }
        runCurrent()
        text.value = "typed"
        advanceTimeBy(TYPING_PAUSE_MILLIS / 2)
        text.value = "stepped"
        runCurrent()
        assertEquals(listOf("", "stepped"), read)
        collecting.cancel()
    }
}
