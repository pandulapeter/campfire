/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SongDrawingModeTest {

    private var file = DRAWN

    @Test
    fun `what was drawn is written on the way out though the scope of the other writes is gone`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val mode = drawingModeIn(scope)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        scope.cancel()

        mode.writeBeforeLeaving()

        assertEquals(PLAIN, file)
    }

    @Test
    fun `what was drawn is written on the way out though the screen left just before with nowhere to write from`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val mode = drawingModeIn(scope)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        scope.cancel()
        mode.finish()

        mode.writeBeforeLeaving()

        assertEquals(PLAIN, file)
    }

    @Test
    fun `the page of a song read for another instrument has its strokes from the file and what was drawn before is written`() = runTest {
        val mode = drawingModeIn(this)
        mode.followReader(listOf("guitar"))
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()

        mode.followReader(listOf("guitar"))
        assertNotNull(mode.active)
        mode.followReader(listOf("ukulele"))
        runCurrent()

        assertNull(mode.active)
        assertNull(mode.drawingOf("song.cho"))
        assertEquals(PLAIN, file)
    }

    private fun drawingModeIn(scope: CoroutineScope) = SongDrawingMode(
        write = { _, edit -> file = edit(file) },
        launch = { block -> scope.launch { block() } },
        sayNothingHere = {},
        askToSave = {},
    )

    private companion object {
        const val PLAIN = "{sov}\nSome words\n{eov}"
        const val DRAWN = "{sov}\n{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0 12 3\"}\nSome words\n{eov}"
    }
}
