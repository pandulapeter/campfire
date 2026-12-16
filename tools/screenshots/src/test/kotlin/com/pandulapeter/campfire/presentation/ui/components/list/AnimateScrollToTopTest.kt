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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class AnimateScrollToTopTest {

    @Test
    fun `the way to the top from the end of a long list composes a few screens of it however late its frames are`() = runComposeUiTest {
        val gridState = LazyGridState(firstVisibleItemIndex = ROWS - 1)
        val isScrolling = mutableStateOf(false)
        val composed = mutableSetOf<Int>()
        setContent {
            LazyVerticalGrid(columns = GridCells.Fixed(1), state = gridState, modifier = Modifier.size(width = 200.dp, height = (ROWS_PER_SCREEN * 50).dp)) {
                items(ROWS) { index ->
                    LaunchedEffect(Unit) { composed += index }
                    Box(modifier = Modifier.height(50.dp))
                }
            }
            if (isScrolling.value) LaunchedEffect(Unit) { gridState.animateScrollToTop() }
        }
        waitForIdle()
        composed.clear()
        mainClock.autoAdvance = false
        isScrolling.value = true
        repeat(10) { mainClock.advanceTimeByFrame() }
        mainClock.advanceTimeBy(milliseconds = 5_000, ignoreFrameDuration = true)
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(0 to 0, gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset)
        assertTrue(composed.size < ROWS_PER_SCREEN * 15, "${composed.size} rows were composed on the way.")
    }
}

private const val ROWS = 3_000
private const val ROWS_PER_SCREEN = 10
