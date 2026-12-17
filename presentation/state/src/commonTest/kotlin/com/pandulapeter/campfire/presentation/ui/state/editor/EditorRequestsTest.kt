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

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class EditorRequestsTest {

    private val requests = EditorRequests()

    private fun picture(editorKey: String, name: String) = EditorImageInsertion(editorKey = editorKey, names = listOf(name), place = EditorImagePlace.Caret)

    private val EditorRequest.name get() = (this as EditorImageInsertion).names.single()

    @Test
    fun `what was asked between two screens of an editor reaches the next one once and in order`() = runTest {
        val first = mutableListOf<String>()
        val screen = launch { requests.collectFor("a") { first += it.name } }
        requests.ask(picture("a", "1.png"))
        runCurrent()
        screen.cancel()
        requests.ask(picture("a", "2.png"))
        requests.ask(picture("a", "3.png"))
        runCurrent()
        val second = mutableListOf<String>()
        backgroundScope.launch { requests.collectFor("a") { second += it.name } }
        runCurrent()
        assertEquals(listOf("1.png"), first)
        assertEquals(listOf("2.png", "3.png"), second)
    }

    @Test
    fun `a request asked as its screen is leaving is not lost`() = runTest {
        val answered = mutableListOf<String>()
        val screen = launch { requests.collectFor("a") { answered += it.name } }
        runCurrent()
        requests.ask(picture("a", "1.png"))
        screen.cancel()
        runCurrent()
        assertEquals(emptyList(), answered)
        backgroundScope.launch { requests.collectFor("a") { answered += it.name } }
        runCurrent()
        assertEquals(listOf("1.png"), answered)
    }

    @Test
    fun `an editor takes only what was asked of it and nothing is kept for one that is gone`() = runTest {
        requests.ask(picture("a", "1.png"))
        requests.ask(picture("b", "2.png"))
        requests.ask(picture("gone", "3.png"))
        val answered = mutableListOf<String>()
        backgroundScope.launch { requests.collectFor("b") { answered += it.name } }
        runCurrent()
        assertEquals(listOf("2.png"), answered)
        requests.onEditorsChanged(setOf("a", "b"))
        backgroundScope.launch { requests.collectFor("a") { answered += it.name } }
        backgroundScope.launch { requests.collectFor("gone") { answered += it.name } }
        runCurrent()
        assertEquals(listOf("2.png", "1.png"), answered)
    }

    @Test
    fun `what an answer asks for in turn is answered too`() = runTest {
        val answered = mutableListOf<String>()
        backgroundScope.launch {
            requests.collectFor("a") {
                answered += it.name
                if (it.name == "1.png") requests.ask(picture("a", "2.png"))
            }
        }
        requests.ask(picture("a", "1.png"))
        runCurrent()
        assertEquals(listOf("1.png", "2.png"), answered)
    }
}
