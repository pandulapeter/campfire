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

import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_picture
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A song holding nothing but a note and a picture, as a picture imported as a song does, on the editor's Visual pane: both
 * drawn, and moved, removed, and typed beside as they are beside a section.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualLooseSongTest {

    private val inSheet = hasAnyAncestor(isDialog())
    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `a picture and a note alone in a song are drawn with no section of their own`() = runLooseTest {
        assertDrawn(hasText(NOTE) and hasClickAction())
        assertDrawn(picture() and hasContentDescription(string(Res.string.song_image)))
        assertEquals(0, onAllNodes(hasText(string(Res.string.backing_section_untitled, 1))).fetchSemanticsNodes().size)
    }

    @Test
    fun `a note alone with a picture is moved past it from its sheet and offers no move past the song’s ends`() = runLooseTest {
        assertDrawn(hasText(NOTE) and hasClickAction())
        tap(hasText(NOTE) and hasClickAction() and !inSheet)
        val moveUp = hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet
        val moveDown = hasText(string(Res.string.setlists_move_down)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(moveDown).fetchSemanticsNodes().isNotEmpty() }
        onNode(moveUp).assertIsNotEnabled()
        tap(moveDown)
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(moveDown and isNotEnabled()).fetchSemanticsNodes().isNotEmpty() }
        onNode(moveUp).assertIsEnabled()
        closeSheet()
        save("$HEADER\n$PICTURE_LINE\n$NOTE_LINE\n")
    }

    @Test
    fun `a picture alone with a note is removed from its sheet`() = runLooseTest {
        assertDrawn(picture())
        onNode(picture()).performTouchInput { click(Offset(30f * density, 10f * density)) }
        tap(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        save("$HEADER\n$NOTE_LINE\n")
    }

    @Test
    fun `a verse added after them is typed into at once and leaves them as they were`() = runLooseTest {
        assertDrawn(hasText(NOTE) and hasClickAction())
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction()).onLast().performScrollTo().performClick()
        tap(hasText(string(Res.string.visual_section)) and inMenu)
        tap(hasText(string(Res.string.song_editor_section_verse)) and hasClickAction() and inMenu)
        val typed = hasSetTextAction() and isFocused() and !inSheet
        assertDrawn(typed)
        onNode(typed).performTextInput("Words")
        save("$HEADER\n$NOTE_LINE\n$PICTURE_LINE\n\n{start_of_verse}\nWords\n{end_of_verse}\n")
    }

    private fun AppTestScope.picture() = hasText(string(Res.string.song_details_attachment_picture)) and hasClickAction() and !inSheet

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.closeSheet() {
        pressBack()
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.save(expected: String) {
        val file = File(library, SONG_PATH)
        val before = file.readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { file.readText() != before }
        assertEquals(expected, file.readText())
    }

    private fun runLooseTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "$HEADER\n$NOTE_LINE\n$PICTURE_LINE\n".encodeToByteArray(), "files/$IMAGE" to IMAGE_BYTES),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        assertDrawn(hasContentDescription(string(Res.string.visual_add_here)))
        block()
    }

    private companion object {
        const val TITLE = "Campfire loose song test"
        const val SONG_PATH = "songs/campfire_tests-loose.cho"
        const val HEADER = "{title: $TITLE}\n{artist: Campfire Tests}\n"
        const val NOTE = "Play it slowly"
        const val NOTE_LINE = "{comment: $NOTE}"
        val IMAGE_BYTES = png()
        val IMAGE = libraryName(IMAGE_BYTES)
        val PICTURE_LINE = "{image: src=\"$IMAGE\"}"
    }
}
