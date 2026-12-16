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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * A letter typed into a long song costs about what one typed into as long a text with nothing to highlight does: the
 * field draws only the lines on screen highlighted, so how many chords the rest of the song holds does not count. Timed
 * against each other in the same run, by the fastest of several letters each, so a slow machine slows both alike.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorTypingCostTest {

    @Test
    fun `a letter typed into a long song full of chords costs about what one typed into plain text of its length does`() {
        val chords = fastestLetter(CHORD_LINE)
        val words = fastestLetter(CHORD_LINE.replace('[', ' ').replace(']', ' '))
        assertTrue(chords < words * MAX_RATIO, "A letter took $chords among chords and $words among plain words.")
    }

    /**
     * Opens a song of [LINES] times [line] in the editor and types letters into it on its first screen, giving the
     * fastest's time.
     */
    private fun fastestLetter(line: String): Duration {
        var fastest = Duration.INFINITE
        runAppTest(window = TestWindow.DESKTOP, libraryFiles = mapOf("songs/$FILE.cho" to song(line).encodeToByteArray())) {
            tap(hasText(TITLE) and hasClickAction())
            tap(hasContentDescription(string(Res.string.songs_actions)))
            tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            fastest = fastestLetterInEditor()
        }
        return fastest
    }

    private fun AppTestScope.fastestLetterInEditor(): Duration {
        val field = onNode(hasSetTextAction())
        val text = field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        field.performTextInputSelection(TextRange(text.indexOf(TYPED_AFTER) + TYPED_AFTER.length))
        waitForIdle()
        var fastest = Duration.INFINITE
        repeat(LETTERS) {
            val started = TimeSource.Monotonic.markNow()
            field.performTextInput("a")
            waitForIdle()
            fastest = minOf(fastest, started.elapsedNow())
        }
        return fastest
    }

    private fun song(line: String) = buildString {
        appendLine("{title: $TITLE}")
        appendLine("{artist: Campfire Tests}")
        repeat(LINES) { appendLine(line) }
    }
}

private const val FILE = "campfire_tests-a_long_song"
private const val TITLE = "A Long Song"
private const val CHORD_LINE = "[Am]There is a [C]house in [D]New Or[F]leans they [Am]call the [C]Rising [E7]Sun"
private const val TYPED_AFTER = "Campfire Tests"
private const val LINES = 2_000
private const val LETTERS = 12
private const val MAX_RATIO = 3
private const val TIMEOUT_MILLIS = 10_000L
