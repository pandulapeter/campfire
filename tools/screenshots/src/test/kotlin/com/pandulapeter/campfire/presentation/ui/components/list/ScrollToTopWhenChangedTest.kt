/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class ScrollToTopWhenChangedTest {

    @Test
    fun `a list scrolled back to its top while it is read stays there as more of it comes in above`() = runComposeUiTest {
        val listState = LazyGridState()
        var rows by mutableStateOf((200..299).toList())
        var isLoading by mutableStateOf(true)
        setContent {
            ScrollToTopWhenChanged(listState = listState, key = "all", isLoading = isLoading, contents = rows)
            LazyVerticalGrid(modifier = Modifier.size(width = 300.dp, height = 500.dp), columns = GridCells.Fixed(1), state = listState) {
                items(items = rows, key = { it }) { BasicText(modifier = Modifier.height(50.dp), text = "$it") }
            }
        }
        val list = onNode(hasScrollToIndexAction())
        list.performTouchInput { swipeUp() }
        waitForIdle()
        assertTrue(listState.firstVisibleItemIndex > 0)
        repeat(3) { list.performTouchInput { swipeDown() } }
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        rows = (100..299).toList()
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
        rows = (0..299).toList()
        isLoading = false
        waitForIdle()
        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Test
    fun `a list scrolled on while it is read stays on the row it was scrolled to`() = runComposeUiTest {
        val listState = LazyGridState()
        var rows by mutableStateOf((100..299).toList())
        setContent {
            ScrollToTopWhenChanged(listState = listState, key = "all", isLoading = true, contents = rows)
            LazyVerticalGrid(modifier = Modifier.size(width = 300.dp, height = 500.dp), columns = GridCells.Fixed(1), state = listState) {
                items(items = rows, key = { it }) { BasicText(modifier = Modifier.height(50.dp), text = "$it") }
            }
        }
        onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        waitForIdle()
        val index = listState.firstVisibleItemIndex
        rows = (0..299).toList()
        waitForIdle()
        assertEquals(index + 100, listState.firstVisibleItemIndex)
    }
}
