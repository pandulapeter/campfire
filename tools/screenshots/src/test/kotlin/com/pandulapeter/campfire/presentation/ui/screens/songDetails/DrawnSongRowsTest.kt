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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.drawing_pen
import com.pandulapeter.campfire.presentation.resources.drawing_remove_all
import com.pandulapeter.campfire.presentation.resources.export_song_saved
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_draw
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.ui.drawing.MarkedLine
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive

/** The rows of a song that is drawn on: each has room for chords for as long as a stroke is shown or the tools are open. */
@OptIn(ExperimentalTestApi::class)
internal class DrawnSongRowsTest {

    @Test
    fun `every row has room for chords in a song with strokes - and only those with chords in one without`() = runAppTest(
        libraryFiles = mapOf("songs/$LANTERNS" to songOf("Lanterns", "lanterns").encodeToByteArray(), "songs/$ROPES" to songOf("Ropes", "ropes", STROKE).encodeToByteArray()),
    ) {
        openSong("Lanterns")
        assertTrue(!hasEvenRows("lanterns"), "A row without chords has room for them.")
        pressBack()
        openSong("Ropes")
        assertTrue(hasEvenRows("ropes"), "A row has no room for chords.")
        // What the page is arranged by is what it draws: the next line starts where this one ends.
        val (line, next) = listOf("ropes", "Next").map { word -> onNode(drawing(word), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        assertEquals(line.top + layoutHolding("ropes").size.height, next.top, 1.5f)
    }

    @Test
    fun `strokes that are not shown leave only the rows with chords room for them`() = runAppTest(
        extraPreferences = mapOf("areDrawingsEnabled" to JsonPrimitive(false)),
        libraryFiles = mapOf("songs/$ROPES" to songOf("Ropes", "ropes", STROKE).encodeToByteArray()),
    ) {
        openSong("Ropes")
        assertTrue(!hasEvenRows("ropes"), "A row without chords has room for them.")
    }

    @Test
    fun `the rows move apart at once as the tools open and back as they close with nothing drawn - the reader kept at their line`() {
        for (layout in SongLayout.entries) runAppTest(libraryFiles = mapOf("songs/$LANTERNS" to LONG_SONG.encodeToByteArray()), songLayout = layout) {
            openSong("Lanterns")
            layoutHolding("bird100")
            if (layout == SongLayout.PAGES) {
                repeat(3) { tap(hasContentDescription(string(Res.string.song_details_next_page)) and hasClickAction()) }
            } else {
                onRoot().performTouchInput { swipe(start = Offset(150f, 500f), end = Offset(150f, 100f), durationMillis = 600) }
            }
            waitForIdle()
            val read = linesInView().keys.first()
            assertTrue(read != "bird100", "The song was not read on.")
            assertTrue(!hasEvenRows(read), "A row without chords has room for them.")
            tap(hasContentDescription(string(Res.string.songs_actions)))
            mainClock.autoAdvance = false
            onNode(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup())).performTouchInput { click() }
            var frames = 0
            while (!hasEvenRows(read) && frames++ < 60) mainClock.advanceTimeByFrame()
            val placed = linesInView()
            assertTrue(hasEvenRows(read), "The rows kept apart only where they hold chords.")
            mainClock.autoAdvance = true
            waitForIdle()
            assertEquals(linesInView(), placed, "The song was still moving as it could be drawn on.")
            assertTrue(read in placed, "$read was read, and ${placed.keys} are shown to draw on.")
            tap(hasContentDescription(string(Res.string.close)))
            assertTrue(!hasEvenRows(read), "The rows stay apart with nothing drawn.")
            assertTrue(read in linesInView(), "$read was read, and ${linesInView().keys} are shown once the tools closed.")
        }
    }

    @Test
    fun `a circle round words of two rows is round them as it is saved and left, at another width, and once the song is opened again`() = runAppTest(
        libraryFiles = mapOf("songs/$LANTERNS" to songOf("Lanterns", "lanterns").encodeToByteArray()),
    ) {
        openSong("Lanterns")
        startDrawing()
        val line = onNode(drawing("lanterns"), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val layout = layoutHolding("lanterns")
        val word = layout.getBoundingBox(layout.getLineEnd(1, visibleEnd = true) - 2)
        val circle = Rect(line.left + word.left - 60f, line.top + layout.getLineBaseline(0) - 20f, line.left + word.right + 10f, line.top + layout.getLineBaseline(1) + 8f)
        onRoot().performTouchInput {
            down(circle.topLeft)
            listOf(circle.topRight, circle.bottomRight, circle.bottomLeft, circle.topLeft).forEach { moveTo(it) }
            up()
        }
        save()
        val circled = circledWords()
        assertTrue(circled.size > 1, "Only $circled are in the circle.")
        tap(hasContentDescription(string(Res.string.close)))
        assertCircled(circled, "As the tools closed")
        resizeWindow(700.dp, 400.dp)
        assertCircled(circled, "At another width")
        resizeWindow(360.dp, 640.dp)
        pressBack()
        openSong("Lanterns")
        assertCircled(circled, "Opened again")
        recreate()
        assertCircled(circled, "Created again")
    }

    @Test
    fun `strokes that arrive move the rows of the open song apart and taken out they let them together`() = runAppTest(
        libraryFiles = mapOf("songs/$LANTERNS" to songOf("Lanterns", "lanterns").encodeToByteArray()),
    ) {
        openSong("Lanterns")
        assertTrue(!hasEvenRows("lanterns"), "A row without chords has room for them.")
        runBlocking { viewModel.songTextStore.editSongText(LANTERNS) { songOf("Lanterns", "lanterns", STROKE) } }
        waitUntil(timeoutMillis = WAIT_MILLIS) { hasEvenRows("lanterns") }
        startDrawing()
        tap(hasContentDescription(string(Res.string.drawing_pen)))
        tap(hasText(string(Res.string.drawing_remove_all)))
        assertTrue(hasEvenRows("lanterns"), "The rows moved under the pen.")
        save()
        tap(hasContentDescription(string(Res.string.close)))
        assertTrue(!hasEvenRows("lanterns"), "The rows stay apart with no stroke left.")
    }

    private fun AppTestScope.startDrawing() {
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.song_details_draw)) and hasAnyAncestor(isPopup()))
        waitForIdle()
    }

    private fun AppTestScope.save() {
        tap(hasContentDescription(string(Res.string.save)))
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(string(Res.string.export_song_saved))).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
    }

    private fun AppTestScope.assertCircled(words: List<String>, time: String) {
        assertEquals(words, circledWords(), time)
        assertTrue(hasEvenRows("lanterns"), "$time the rows are not apart.")
    }

    /** The words in the song's one stroke as the page draws it. */
    private fun AppTestScope.circledWords(): List<String> {
        val layout = layoutHolding("lanterns")
        val mark = ChordProLyricMarks.marksIn(File(songsFolder, LANTERNS).readText()).values.single().single()
        val pieces = MarkedLine(layout.layoutInput.density, WordPlaces(), layout = { layout }).piecesOf(mark)
        return Regex("\\S+").findAll(layout.layoutInput.text).filter { word ->
            val center = (layout.getBoundingBox(word.range.first).topLeft + layout.getBoundingBox(word.range.last).bottomRight) / 2f
            val y = layout.getLineBaseline(layout.getLineForOffset(word.range.first)) - 4f
            pieces.any { piece -> center.x in piece.left..piece.right && y in piece.top..piece.bottom }
        }.map { it.value }.toList()
    }

    /** Where the lines of [LONG_SONG] wholly on the screen start, by the word each has alone. */
    private fun AppTestScope.linesInView(): Map<String, Offset> = onAllNodes(drawing("bird"), useUnmergedTree = true).fetchSemanticsNodes()
        .filter { it.boundsInRoot.height >= it.size.height - 1f && it.positionInRoot.y >= 64f * density.density }
        .associate { Regex("bird\\d+").find(it.layout()!!.layoutInput.text)!!.value to it.positionInRoot }

    /** Whether the rows of the line holding [word], its chord over the first alone, are as tall as one another. */
    private fun AppTestScope.hasEvenRows(word: String): Boolean {
        val heights = rowHeights(word)
        assertTrue(heights.size > 1, "The line fits its column.")
        return heights.max() - heights.min() <= 1f
    }

    private fun AppTestScope.rowHeights(word: String) = layoutHolding(word).let { layout -> List(layout.lineCount) { layout.getLineBottom(it) - layout.getLineTop(it) } }

    private fun AppTestScope.layoutHolding(word: String): TextLayoutResult {
        waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(drawing(word), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        if (mainClock.autoAdvance) waitForIdle()
        return onNode(drawing(word), useUnmergedTree = true).assertIsDisplayed().fetchSemanticsNode().layout()!!
    }

    private fun drawing(word: String) = SemanticsMatcher("draws $word") { it.layout()?.layoutInput?.text?.contains(word) == true }

    private fun SemanticsNode.layout(): TextLayoutResult? {
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
        return layouts.singleOrNull()
    }

    private companion object {
        const val LANTERNS = "lanterns.cho"
        const val ROPES = "ropes.cho"
        const val MARK = "{x_campfire_mark:"
        const val STROKE = "$MARK tool=\"pen\" color=\"red\" at=\"8\" path=\"0 0 40 10\"}\n"
        const val WAIT_MILLIS = 10_000L

        fun songOf(title: String, word: String, stroke: String = "") =
            "{title: $title}\n\n{start_of_verse}\n$stroke[F]Low over the $word and the boats that are coming home the paper birds are flying on and on\nNext line\n{end_of_verse}\n"

        val LONG_SONG = "{title: Lanterns}\n" + List(40) { verse ->
            "\n{start_of_verse}\n" + List(3) { "[F]Low over the harbour bird${100 + verse * 3 + it} and the boats that are coming home the paper lanterns are burning on and on\n" }.joinToString("") + "{end_of_verse}\n"
        }.joinToString("")
    }
}
