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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.new_song_placeholder_title
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_artist
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The title and the artist at the head of the editor's Visual pane, each opening Edit song details on its own field. */
@OptIn(ExperimentalTestApi::class)
internal class EditorSongHeadingTest {

    private val focusedField = hasSetTextAction() and isFocused() and hasAnyAncestor(isDialog())

    @Test
    fun `the artist pressed is typed on from its end and is one step of Undo`() = runHeadingTest("{title: $TITLE}\n{artist: $ARTIST}\n") {
        tap(headingLine(ARTIST))
        await(focusedField)
        assertEquals(ARTIST, onNode(focusedField).fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        onNode(focusedField).performTextInput(" and Friends")
        finishForm()
        await(headingLine("$ARTIST and Friends"))
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        await(headingLine(ARTIST))
    }

    @Test
    fun `the title pressed opens on the title and Save writes it`() = runHeadingTest("{title: $TITLE}\n{subtitle: Live}\n{artist: $ARTIST}\n") {
        tap(headingLine("$TITLE (Live)"))
        await(focusedField)
        onNode(focusedField).performTextInput(" Two")
        finishForm()
        await(headingLine("$TITLE Two (Live)"))
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction())
        waitForLibrary { "{title: $TITLE Two}\n{subtitle: Live}\n" in File(library, SONG_PATH).readText() }
    }

    @Test
    fun `a song of no artist asks for one`() = runHeadingTest("{title: $TITLE}\n") {
        tap(headingLine(string(Res.string.visual_add_artist)))
        await(focusedField)
        onNode(focusedField).performTextInput(ARTIST)
        finishForm()
        await(headingLine(ARTIST))
    }

    @Test
    fun `the title of a song nobody named is typed over`() = runHeadingTest("{title: $TITLE}\n{artist: $ARTIST}\n") {
        val placeholder = string(Res.string.new_song_placeholder_title)
        rename(from = TITLE, to = placeholder)
        rename(from = placeholder, to = "Paper boat")
    }

    /** Presses the title [from] and types [to], after clearing the field where [from] is a name of the song's own. */
    private fun AppTestScope.rename(from: String, to: String) {
        tap(headingLine(from))
        await(focusedField)
        if (from == TITLE) onNode(focusedField).performTextClearance()
        onNode(focusedField).performTextInput(to)
        finishForm()
        await(headingLine(to))
    }

    @Test
    fun `Text opens at the start of the song from a page still showing its heading`() = runHeadingTest("{title: $TITLE}\n{artist: $ARTIST}\n") {
        await(headingLine(ARTIST))
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        await(hasSetTextAction())
        assertEquals(TextRange.Zero, onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])
    }

    @Test
    fun `read only mode leaves the title and the artist as plain text`() = runHeadingTest("{title: $TITLE}\n{artist: $ARTIST}\n") {
        await(headingLine(ARTIST))
        viewModel.preferencesController.setPerformanceModeEnabled(true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(headingLine(ARTIST)).fetchSemanticsNodes().isEmpty() }
        // The bar names the song once, and the page's heading once more.
        assertEquals(2, onAllNodes(hasText(ARTIST), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    private fun AppTestScope.headingLine(words: String) = hasClickLabel(string(Res.string.song_details_metadata_edit)) and hasText(words)

    private fun AppTestScope.await(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.finishForm() {
        tap(hasText(string(Res.string.done)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    private fun runHeadingTest(header: String, block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "$header\n{start_of_verse}\n[G]Down by the [C]water\n{end_of_verse}\n".encodeToByteArray()),
        window = TestWindow.DESKTOP,
    ) {
        tap(hasText(TITLE, substring = true) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire heading test"
        const val ARTIST = "Campfire Tests"
        const val SONG_PATH = "songs/campfire_tests-heading.cho"
    }
}
