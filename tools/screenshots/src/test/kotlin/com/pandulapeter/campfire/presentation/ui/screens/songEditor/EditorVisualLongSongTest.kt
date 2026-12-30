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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_go_to_part
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A song far longer than the screen on the editor's Visual pane, in a phone's window: a link takes the page to its last
 * part and back to its first, however many parts lie between, and a section held at the page's bottom is carried down
 * past parts that were far below the screen when the drag began, landing where it was dropped.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualLongSongTest {

    @Test
    fun `a link takes the page to a part far down a long song and back`() = runLongSongTest {
        val toPart = hasContentDescription(text(Res.string.backing_go_to_part, PART)) and hasClickAction()
        val toGrid = hasContentDescription(text(Res.string.backing_go_to_part, GRID)) and hasClickAction()
        val lastLine = hasContentDescription(LAST_LINE)
        tap(toPart)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(lastLine) }
        tap(toGrid)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(toPart) }
    }

    @Test
    fun `a section held at the page’s bottom is carried past parts far below and lands where it is dropped`() = runLongSongTest {
        val onScreenAtStart = (1..VERSES).filter { onAllNodes(hasContentDescription(lineOf(it, 1))).fetchSemanticsNodes().isNotEmpty() }
        val handle = onAllNodes(hasContentDescription(string(Res.string.backing_reorder_sections)))[1].getBoundsInRoot()
        val grab = Offset((handle.left + handle.right).value / 2, (handle.top + handle.bottom).value / 2)
        val held = Offset(grab.x, windowSize.height - HELD_ABOVE_BOTTOM)
        mainClock.autoAdvance = false
        try {
            onRoot().performTouchInput {
                down(grab)
                moveTo(grab + Offset(0f, viewConfiguration.touchSlop * 2))
            }
            for (step in 1..MOVE_FRAMES) {
                onRoot().performTouchInput { moveTo(grab + (held - grab) * (step / MOVE_FRAMES.toFloat())) }
                mainClock.advanceTimeByFrame()
            }
            repeat(HELD_FRAMES) {
                onRoot().performTouchInput { moveTo(held) }
                mainClock.advanceTimeByFrame()
            }
            onRoot().performTouchInput { up() }
        } finally {
            mainClock.autoAdvance = true
        }
        waitForIdle()
        save()
        val text = File(library, SONG_PATH).readText()
        val landedAfter = (2..VERSES).last { text.indexOf(headOf(it)) in 0 until text.indexOf(headOf(1)) }
        assertTrue(landedAfter > (onScreenAtStart.maxOrNull() ?: 0), "Verse 1 landed after verse $landedAfter, among the parts composed at the start: $onScreenAtStart.")
        assertTrue(text.indexOf(lineOf(1, 1)) > text.indexOf(headOf(1)), "Verse 1 lost its lines.")
    }

    private fun runLongSongTest(block: AppTestScope.() -> Unit) = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        scrollPastSongHeading()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { isOnScreen(hasContentDescription(lineOf(1, 1))) }
        block()
    }

    /** Whether a node [matcher] matches is drawn whole inside the window. */
    private fun AppTestScope.isOnScreen(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().any { node ->
        val bounds = node.boundsInRoot
        bounds.height > 0f && bounds.top >= 0f && bounds.bottom <= windowSize.height
    }

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save() {
        val file = File(library, SONG_PATH)
        val before = file.readText()
        val saveButton = hasContentDescription(string(Res.string.save)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(saveButton and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        tap(saveButton)
        waitForLibrary { file.readText() != before }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 20_000L
        const val TITLE = "Campfire visual long song test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_long_song.cho"
        const val GRID = "Groundwork"
        const val PART = "Last verse"
        const val VERSES = 150
        const val LINES = 6
        const val LAST_LINE = "[G]Embers in the [C]morning"

        /** How far above the window's bottom the section is held: inside the page’s bottom zone. */
        const val HELD_ABOVE_BOTTOM = 16f
        const val MOVE_FRAMES = 20

        /** About two seconds held at the bottom: the page passes several screens of parts. */
        const val HELD_FRAMES = 120

        fun lineOf(verse: Int, line: Int) = "Paper boat $verse line $line"
        fun headOf(verse: Int) = "{start_of_verse: Verse $verse}"

        val SONG = buildString {
            append("{title: $TITLE}\n{artist: Campfire Tests}\n\n")
            append("{start_of_grid: label=\"$GRID\"}\n{x_campfire_hidden}\n| G . . . | C . . . |\n{end_of_grid}\n\n")
            for (verse in 1..VERSES) {
                append("${headOf(verse)}\n")
                for (line in 1..LINES) append("${lineOf(verse, line)}\n")
                append("{end_of_verse}\n\n")
            }
            append("{start_of_verse: $PART}\n{x_campfire_over: $GRID}\n$LAST_LINE\n{end_of_verse}\n")
        }
    }
}
