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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song of thousands of lines written as one block, no blank line in it, on the editor's Visual pane: only the lines near
 * the screen are drawn, as of a song written in sections, and its far end is reached and typed into like its start.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualOneBlockSongTest {

    @Test
    fun `a song of one long block draws the lines near the screen alone and a line is added at its end`() =
        runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
            tap(hasText(TITLE) and hasClickAction())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
            tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
            await(line(1))
            assertEquals(0, countOf(line(LINES / 2)), "A line far below the screen is drawn.")
            assertEquals(0, countOf(line(LINES)), "The last line is drawn at the song’s start.")

            val addLine = hasText(string(Res.string.visual_add_line)) and hasClickAction()
            // What is drawn on the way in turns out higher than it was taken to be, so the end moves as it is reached.
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                onNode(addLine).performScrollTo()
                countOf(line(LINES)) == 1
            }
            assertEquals(0, countOf(line(1)), "The first line is still drawn at the song’s end.")
            tap(addLine)
            await(hasSetTextAction())
            onNode(hasSetTextAction()).performTextInput(ADDED)
            tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled())
            waitForLibrary { ADDED in File(library, SONG_PATH).readText() }
            assertTrue(File(library, SONG_PATH).readText().trimEnd().endsWith("${textOf(LINES)}\n$ADDED"), "The line was not added after the last.")
        }

    private fun AppTestScope.await(matcher: SemanticsMatcher) = waitUntil(timeoutMillis = TIMEOUT_MILLIS) { countOf(matcher) > 0 }

    private fun AppTestScope.countOf(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().size

    private companion object {
        const val TIMEOUT_MILLIS = 20_000L
        const val TITLE = "Campfire one block test"
        const val SONG_PATH = "songs/campfire_tests-one_block.cho"
        const val LINES = 2_000
        const val ADDED = "One more for the road"

        fun textOf(line: Int) = "Paper boat line number $line of the river"
        fun line(line: Int) = hasContentDescription(textOf(line))

        val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n" + (1..LINES).joinToString("\n", transform = ::textOf) + "\n"
    }
}
