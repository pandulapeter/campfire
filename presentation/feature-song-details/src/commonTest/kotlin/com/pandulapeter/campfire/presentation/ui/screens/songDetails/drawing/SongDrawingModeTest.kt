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
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SongDrawingModeTest {

    private var file = DRAWN
    private var isWritable = true
    private var savedCount = 0
    private var answer: ((isSaved: Boolean) -> Unit)? = null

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

    @Test
    fun `Save writes and draws on and Discard goes back to what it wrote`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        mode.save()
        runCurrent()

        assertEquals(PLAIN, file)
        assertEquals(1, savedCount)
        assertSame(drawing, mode.active)
        assertFalse(mode.canSave)
        drawing.undo()
        assertTrue(mode.canSave)
        mode.leave()
        assertNotNull(answer)(false)
        runCurrent()

        assertNull(mode.active)
        assertEquals(PLAIN, file)
    }

    @Test
    fun `a Save that failed says nothing of saving and can be pressed again and is asked about on the way out`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        isWritable = false
        mode.save()
        runCurrent()

        assertEquals(0, savedCount)
        assertTrue(mode.canSave)
        mode.leave()
        assertNotNull(answer)
        assertNotNull(mode.active)
        isWritable = true
        mode.save()
        runCurrent()

        assertEquals(PLAIN, file)
        assertEquals(1, savedCount)
        assertFalse(mode.canSave)
    }

    private fun drawingModeIn(scope: CoroutineScope) = SongDrawingMode(
        write = { _, edit ->
            val edited = edit(file)
            if (isWritable) file = edited
            isWritable
        },
        launch = { block -> scope.launch { block() } },
        sayNothingHere = {},
        saySaved = { savedCount++ },
        askToSave = { answer = it },
    )

    private companion object {
        const val PLAIN = "{sov}\nSome words\n{eov}"
        const val DRAWN = "{sov}\n{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0 12 3\"}\nSome words\n{eov}"
    }
}
