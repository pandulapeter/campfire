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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.WRITE_TIMEOUT_MILLIS
import com.pandulapeter.campfire.screenshots.runAppTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Edit opens the song editor on the line being read, and once a Save has written lines above it, closing the editor shows
 * song details at that line, moved down the page as it now is.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorRoundTripTest {

    @Test
    fun `the editor opens on the line read and song details comes back to it after a Save`() = runAppTest(window = WINDOW, platform = ImpersonatedPlatform.WINDOWS) {
        openSong(RISING_SUN_TITLE)
        repeat(STEPS) { pressKey(Key.DirectionDown) }
        pressWithCtrl(Key.E)
        val read = caretLyrics()
        assertTrue(read.isNotBlank() && !read.startsWith("{"), "The editor did not open with its caret on a line of lyrics: $read")
        assertTrue(read !in FIRST_VERSE, "The editor opened on the song's first verse rather than the line read further down.")
        onNode(hasSetTextAction()).performTextInput(INSERTED)
        pressWithCtrl(Key.S)
        waitForLibrary { INSERTED in File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText() }
        waitForEditorSaved()
        onNodeWithContentDescription(string(Res.string.close)).performClick()
        waitUntil(timeoutMillis = WRITE_TIMEOUT_MILLIS) { isOnScreen(read) }
    }

    private fun AppTestScope.pressKey(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun AppTestScope.pressWithCtrl(key: Key) {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }

    /** The words of the line the editor's caret is on, its chords taken out. */
    private fun AppTestScope.caretLyrics(): String {
        val field = onNode(hasSetTextAction()).fetchSemanticsNode().config
        val text = field[SemanticsProperties.EditableText].text
        val caret = field[SemanticsProperties.TextSelectionRange].min
        val start = text.lastIndexOf('\n', caret - 1) + 1
        val end = text.indexOf('\n', caret).takeIf { it >= 0 } ?: text.length
        return text.substring(start, end).replace(CHORD, "").trim()
    }

    /**
     * Whether a line of the song's lyrics drawn within its viewport is part of [lyrics]: a line is drawn in runs, cut where
     * its chords stand, so a run of a few letters at least, the zero-width space set where a chord stands in a run taken out,
     * and the spaces its name reaches over, which no row may break at, read as spaces.
     */
    private fun AppTestScope.isOnScreen(lyrics: String): Boolean {
        val viewport = songViewport() ?: return false
        val window = viewport.boundsInRoot
        return songPieces(viewport, 0f).any { piece ->
            val run = piece.text.replace(ZERO_WIDTH_SPACE, "").replace(NO_BREAK_SPACE, " ").trim()
            run.length >= MIN_RUN && run in lyrics &&
                piece.bounds.top >= window.top && piece.bounds.bottom <= window.bottom
        }
    }
}

private val CHORD = Regex("\\[[^]]*]")
private const val STEPS = 3

/** Small enough for the last page to start with a verse. */
private val WINDOW = TestWindow(width = 800.dp, height = 600.dp)
private const val FIRST_VERSE = "There is a house in New Orleans You call the Rising Sun"
private val INSERTED = (1..16).joinToString(separator = "") { "A line written above the one read $it\n" }
private const val MIN_RUN = 4
private const val ZERO_WIDTH_SPACE = "\u200B"
private const val NO_BREAK_SPACE = "\u00A0"
