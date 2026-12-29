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

import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.songTextHash
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.state.editor.DrawingDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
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
    private var isGone = false

    /** Whether the song's text is let go of, as once a link has left it: a write that changes nothing then says it was not taken. */
    private var isHeldNowhere = false
    private var savedCount = 0
    private val draft: DrawingDraft = DrawingDraft(songText = { file }, store = { stored = unwritten() })

    /** What the device holds beside the song, brought in line only when asked. */
    private var stored: EditorDraft? = null
    private var onWritten: suspend () -> Unit = {}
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

    @Test
    fun `what is drawn or erased is kept beside the song it leaves alone until Save or Discard or leaving`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        mode.keepDraft()
        assertEquals(DRAWN, file)
        assertEquals(PLAIN, draft.under(null)?.text)

        mode.save()
        runCurrent()
        assertEquals(PLAIN, file)
        assertNull(draft.under(null))

        drawing.undo()
        assertEquals(DRAWN, draft.under(null)?.text)
        mode.leave()
        assertNotNull(answer)(false)
        runCurrent()
        assertNull(draft.under(null))
        assertEquals(PLAIN, file)

        file = DRAWN
        val next = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", next)
        next.clear()
        mode.keepDraft()
        assertEquals(PLAIN, draft.under(null)?.text)
        mode.finish()
        runCurrent()
        assertNull(draft.under(null))
        assertEquals(PLAIN, file)
        // Nothing done before is done again to what the song becomes since.
        file = DRAWN
        assertNull(draft.under(null))
    }

    @Test
    fun `strokes on a song another device changed before the page shows it are kept over the new text`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        file = DRAWN.withAnotherLine()
        drawing.clear()
        mode.keepDraft()
        assertEquals(PLAIN.withAnotherLine(), draft.under(null)?.text)
        assertEquals(songTextHash(file), draft.under(null)?.startingTextHash)
        mode.follow("song.cho", file)
        runCurrent()
        assertEquals(PLAIN.withAnotherLine(), file)
        assertNull(draft.under(null))
    }

    @Test
    fun `strokes the song could not take are kept`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        mode.keepDraft()
        isWritable = false
        mode.finish()
        runCurrent()
        assertEquals(DRAWN, file)
        assertEquals(PLAIN, draft.under(null)?.text)
        isWritable = true
        mode.begin("song.cho", drawing)
        mode.writeBeforeLeaving()
        assertEquals(PLAIN, file)
        assertNull(draft.under(null))
    }

    @Test
    fun `strokes saved before the song was left by a link are not written into it again`() = runTest {
        listOf<suspend (SongDrawingMode) -> Unit>({ it.save() }, { it.writeBeforeLeaving() }).forEach { write ->
            file = DRAWN
            isHeldNowhere = false
            val mode = drawingModeIn(this)
            val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
            mode.begin("song.cho", drawing)
            drawing.clear()
            mode.keepDraft()
            write(mode)
            runCurrent()
            isHeldNowhere = true
            mode.finish()
            runCurrent()
            file = DRAWN
            assertNull(draft.under(null))
        }
    }

    @Test
    fun `strokes on a song that was gone are not written into another text by its name`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        mode.keepDraft()
        isGone = true
        mode.finish()
        runCurrent()
        file = DRAWN.withAnotherLine()
        assertNull(draft.under(null))
    }

    @Test
    fun `strokes the disk refused are kept as they were and not put into what the song becomes`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        mode.keepDraft()
        isWritable = false
        mode.finish()
        runCurrent()
        file = DRAWN.withAnotherLine()
        assertEquals(PLAIN, draft.under(null)?.text)
        assertEquals(songTextHash(DRAWN), draft.under(null)?.startingTextHash)
    }

    @Test
    fun `the copy a quit stored goes once the song has the strokes though drawing goes on`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        stored = unwritten()
        assertEquals(PLAIN, stored?.text)
        mode.writeBeforeLeaving()
        assertNotNull(mode.active)
        assertNull(stored)
    }

    @Test
    fun `strokes given up are gone from the device at once`() = runTest {
        val mode = drawingModeIn(this)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        stored = unwritten()
        assertEquals(PLAIN, stored?.text)
        mode.leave()
        assertNotNull(answer)(false)
        runCurrent()
        assertNull(stored)
    }

    @Test
    fun `the copy goes with the write though the scope is gone before the write is over`() = runTest {
        val scope = CoroutineScope(coroutineContext + Job())
        val mode = drawingModeIn(scope)
        val drawing = SongDrawing(text = DRAWN, readerText = DRAWN)
        mode.begin("song.cho", drawing)
        drawing.clear()
        stored = unwritten()
        onWritten = {
            scope.cancel()
            yield()
        }
        mode.finish()
        runCurrent()
        mode.writeBeforeLeaving()
        assertEquals(PLAIN, file)
        assertNull(stored)
    }

    private fun unwritten() = draft.under(null)

    private fun String.withAnotherLine() = replace("{sov}\n", "{sov}\nAnother line\n")

    private fun drawingModeIn(scope: CoroutineScope) = SongDrawingMode(
        write = { _, edit ->
            val edited = edit(file)
            when {
                isGone -> DrawingWrite.GONE
                !isWritable || isHeldNowhere && edited == file -> DrawingWrite.REFUSED
                else -> DrawingWrite.WRITTEN.also { file = edited }
            }.also { onWritten() }
        },
        draft = draft,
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
