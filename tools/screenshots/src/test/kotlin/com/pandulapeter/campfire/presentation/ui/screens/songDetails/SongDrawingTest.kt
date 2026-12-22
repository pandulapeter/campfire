/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.drawing_eraser
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing on a song: written into its file above the line drawn on as the drawing ends, and shown on the page from then on. */
@OptIn(ExperimentalTestApi::class)
internal class SongDrawingTest {

    @Test
    fun `a stroke over a line is written above it by Done, and is still on the page once the song is read again`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val before = songFile().readText()
        val line = firstLine()
        startDrawing()
        assertEquals(line, firstLine(), "The page moved as drawing started.")
        drawOver(line)
        assertTrue(redIn(line) > 0, "The stroke is not on the page while drawing.")
        assertEquals(before, songFile().readText(), "The song was written before drawing ended.")
        tap(hasContentDescription(string(Res.string.done)))
        waitForLibrary { MARK in songFile().readText() }
        val written = songFile().readText().lines()
        assertTrue(FIRST_WORDS in written[written.indexOfFirst { MARK in it } + 1].replace(CHORD, ""), "The stroke is not above the line drawn on.")
        assertEquals(before, written.filterNot { MARK in it }.joinToString("\n"))
        restart()
        openSong()
        waitUntil(timeoutMillis = WAIT_MILLIS) { redIn(line) > 0 }
    }

    @Test
    fun `a stroke undone or erased leaves the file as it was, and a step back ends the drawing with what is left`() = runAppTest(libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to SONG.encodeToByteArray())) {
        openSong()
        val before = songFile().readText()
        val line = firstLine()
        startDrawing()
        drawOver(line)
        assertTrue(redIn(line) > 0)
        tap(hasContentDescription(string(Res.string.song_editor_undo)))
        assertEquals(0, redIn(line))
        drawOver(line)
        tap(hasContentDescription(string(Res.string.drawing_eraser)))
        drawOver(line)
        assertEquals(0, redIn(line))
        pressBack()
        waitForIdle()
        onNode(hasContentDescription(string(Res.string.songs_actions))).assertExists()
        assertEquals(before, songFile().readText())
    }

    @Test
    fun `read only mode offers no drawing`() = runAppTest(extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true))) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        onNode(hasText(string(Res.string.song_details_draw))).assertDoesNotExist()
    }

    @Test
    fun `with the drawings switched off none is offered`() = runAppTest(extraPreferences = mapOf("areDrawingsEnabled" to JsonPrimitive(false))) {
        openSong()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        onNode(hasText(string(Res.string.song_details_draw))).assertDoesNotExist()
    }

    private fun AppTestScope.songFile() = File(songsFolder, HOUSE_OF_THE_RISING_SUN)

    private fun AppTestScope.startDrawing() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    private fun AppTestScope.firstLine(): Rect {
        waitForIdle()
        return onAllNodes(hasContentDescription("There", substring = true)).fetchSemanticsNodes().first().boundsInRoot
    }

    private fun AppTestScope.drawOver(line: Rect) {
        val y = line.bottom - 8f
        onRoot().performTouchInput { swipe(start = Offset(line.left + 10f, y), end = Offset(line.left + 110f, y), durationMillis = 200) }
        waitForIdle()
    }

    /** How many pixels of [line] are as red as the pen. */
    private fun AppTestScope.redIn(line: Rect): Int {
        waitForIdle()
        val map = captureWindow().toPixelMap()
        return (line.left.toInt() until line.right.toInt()).sumOf { x ->
            (line.top.toInt() until line.bottom.toInt()).count { y -> map[x, y].let { it.red > 0.7f && it.green < 0.4f && it.blue < 0.4f } }
        }
    }
}

private const val SONG = "{title: House of the Rising Sun}\n{artist: Traditional American}\n\n{start_of_verse}\n[Am]There is a [C]house\nIn New Orleans\n{end_of_verse}\n"
private const val MARK = "{x_campfire_mark:"
private const val FIRST_WORDS = "There is a house"
private val CHORD = Regex("\\[[^]]*]")
private const val WAIT_MILLIS = 10_000L
