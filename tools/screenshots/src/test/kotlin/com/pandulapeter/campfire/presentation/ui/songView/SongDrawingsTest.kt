/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The drawings a song writes out itself (`{start_of_svg}`): a sign an `<img>` puts over a word, one standing by itself in
 * the color of the page's text, and the editor's Visual pane typing into a line that holds one.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongDrawingsTest {

    @Test
    fun `a sign stands over its word and a drawing naming no color shows on either theme`() {
        listOf(false, true).forEach { isDark ->
            runAppTest(appearance = TestAppearance(isDark = isDark), libraryFiles = library) {
                tap(hasText(TITLE) and hasClickAction())
                waitForIdle()
                val line = onNode(hasContentDescription(LINE)).captureToImage().toPixelMap()
                val sign = line.redPixels()
                assertTrue(sign.isNotEmpty(), "The sign is not drawn.")
                assertTrue(sign.maxOf { it.y } < line.height / 2f, "The sign reaches down to ${sign.maxOf { it.y }} of ${line.height}, into the words.")
                // Its word is the last of the line, which the sign starts with and is not as wide as.
                val words = line.inkedColumns(from = line.height * 3 / 4)
                assertTrue(sign.minOf { it.x } > words.last() / 2f && sign.maxOf { it.x } < words.last(), "The sign is at ${sign.minOf { it.x }}, its line ends at ${words.last()}.")

                val drawing = onNode(hasContentDescription(string(Res.string.song_image))).captureToImage().toPixelMap()
                assertEquals(isDark, drawing[drawing.width / 2, drawing.height / 2].luminance() > 0.5f, "The drawing is not in the color of the text.")
            }
        }
    }

    @Test
    fun `typing into a line keeps its picture once whether its chords are over the words or among them`() {
        listOf(false, true).forEach { isInline ->
            runAppTest(window = TestWindow.DESKTOP, libraryFiles = library) {
                viewModel.preferencesController.setChordsShownInline(isInline)
                openVisual()
                // The sign stands over the start of its word, so its right edge is over a letter inside it.
                val sign = onNode(hasContentDescription(LINE)).captureToImage().toPixelMap().redPixels()
                onNode(hasContentDescription(LINE)).performTouchInput { click(Offset(sign.maxOf { it.x }, height * 3 / 4f)) }
                waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }
                "ab c".forEach { onNode(hasSetTextAction() and isFocused()).performTextInput(it.toString()) }
                assertTrue(onNode(hasSetTextAction() and isFocused()).captureToImage().toPixelMap().redPixels().isNotEmpty(), "The sign is gone while its line is typed into.")
                tap(hasContentDescription(string(Res.string.save)))
                waitForEditorSaved()

                val written = File(library, SONG_PATH).readText()
                assertTrue(Regex("dy=14/>s\\w*ab c\\w*l\n").containsMatchIn(written), written)
                assertEquals(SONG, written.replace("ab c", ""))
            }
        }
    }

    @Test
    fun `a picture wider than the page is fitted to it on the page and on the Visual pane`() {
        val song = SONG.replace(LINE_WITH_SIGN, """<img id="sign" scale=9,3/>still""")
        runAppTest(window = TestWindow.PHONE, libraryFiles = mapOf(SONG_PATH to song.encodeToByteArray())) {
            setTextScale(2f)
            fun assertWhole(place: String) {
                val sign = onNode(hasText("still", substring = true) or hasContentDescription("still")).captureToImage().toPixelMap().redPixels()
                assertTrue(sign.isNotEmpty(), "The picture is off the page $place.")
                val width = sign.maxOf { it.x } - sign.minOf { it.x }
                val height = sign.maxOf { it.y } - sign.minOf { it.y }
                // Its first and last row may each be half covered, and so not counted as red.
                assertEquals(width * 31f / (3 * 40f), height, 3f, "The picture is cut to $width by $height $place")
            }
            tap(hasText(TITLE) and hasClickAction())
            waitForIdle()
            assertWhole("on the page")
            // The switch to the pane is found by its name, which larger text leaves no room for.
            setTextScale(1f)
            openEditorVisual()
            setTextScale(2f)
            waitForIdle()
            scrollPastSongHeading()
            assertWhole("on the Visual pane")
        }
    }

    private fun AppTestScope.openVisual() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        openEditorVisual()
    }

    private fun AppTestScope.openEditorVisual() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun PixelMap.redPixels() = (0 until width).flatMap { x -> (0 until height).map { Offset(x.toFloat(), it.toFloat()) } }
        .filter { point -> this[point.x.toInt(), point.y.toInt()].let { it.red > 0.9f && it.green < 0.1f && it.blue < 0.1f } }

    /** The columns something is drawn in at the rows [from] on. */
    private fun PixelMap.inkedColumns(from: Int): List<Int> {
        fun Color.isInk() = kotlin.math.abs(luminance() - this@inkedColumns[0, 0].luminance()) > 0.2f
        return (0 until width).filter { x -> (from until height).any { y -> this[x, y].isInk() } }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire drawings test"
        const val SONG_PATH = "songs/campfire_tests-drawings.cho"
        const val LINE = "Nine [A]months or [G]better still"
        const val LINE_WITH_SIGN = """Nine [A]months or [G]better <img id="sign" scale=0.25 w=0 dy=14/>still"""
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}

            {start_of_verse}
            $LINE_WITH_SIGN
            {end_of_verse}

            {start_of_svg}
            id=sign
            <svg xmlns="http://www.w3.org/2000/svg" version="1.0" width="40" height="31">
              <path d="M0 0h40v31h-40z" fill="#f00"/>
            </svg>
            {end_of_svg}

            {start_of_svg}
            <svg width="60" height="60"><circle cx="30" cy="30" r="28"/></svg>
            {end_of_svg}

        """.trimIndent()
        val library = mapOf(SONG_PATH to SONG.encodeToByteArray())
    }
}
