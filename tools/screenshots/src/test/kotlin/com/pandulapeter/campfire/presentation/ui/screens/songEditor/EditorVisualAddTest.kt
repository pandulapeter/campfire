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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.picture_source_files
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_picture
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_picture_medium
import com.pandulapeter.campfire.presentation.resources.visual_picture_replace
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isPopup
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollPastSongHeading
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Add on the editor's Visual pane, one menu wherever it stands: Bars opens the dropdown of names Add bars had and writes
 * the bars named after the part it stands under, a tab added is typed into as written at once (from a line typed into, the
 * focus going straight to it, so a touch keyboard stays up), and a picture added from a line goes right after it, sized in
 * its own sheet and replaced there on the same line.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualAddTest {

    private val inMenu = hasAnyAncestor(isPopup())

    @Test
    fun `Add’s Bars writes bars named from its dropdown after the song’s last part`() = runAddTest {
        openSongEndAdd()
        tap(hasText(string(Res.string.visual_bars)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_intro)) and hasClickAction() and inMenu)
        save()
        val text = songFile().readText()
        assertTrue(text.indexOf("{start_of_grid: Intro}") > text.indexOf("{end_of_verse}"), text)
    }

    @Test
    fun `a tab added at the song’s end is typed into as written at once`() = runAddTest {
        openSongEndAdd()
        tap(hasText(string(Res.string.song_editor_section_tab)) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and isFocused() and !hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty() }
        save()
        assertEquals(1, songFile().readText().lines().count { it == "{start_of_tab}" })
    }

    @Test
    fun `a tab added from a line typed into takes the focus straight from the line`() = runAddTest {
        onNode(hasContentDescription(LINE)).performTouchInput { click(Offset(width / 2f, height - CHORD_INSET)) }
        val typed = hasSetTextAction() and isFocused() and !hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(typed).fetchSemanticsNodes().isNotEmpty() }
        keyboardHeight = KEYBOARD_HEIGHT
        waitForIdle()
        openLineAdd()
        val tab = hasText(string(Res.string.song_editor_section_tab)) and hasClickAction() and inMenu
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(tab).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        // The focus moves as the entry is pressed, the page only with the next frame: passing through anything else than a
        // field it would drop a phone's keyboard, which nothing but the focus shows here.
        mainClock.autoAdvance = false
        onNode(tab).performClick()
        assertEquals(1, onAllNodes(typed and hasText(LINE_WORD, substring = true)).fetchSemanticsNodes().size)
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(typed and hasText("{start_of_tab}", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        assertEquals(1, onAllNodes(typed and hasText("{start_of_tab}", substring = true)).fetchSemanticsNodes().size)
        save()
        val text = songFile().readText()
        assertEquals(1, text.lines().count { it == "{start_of_tab}" }, text)
        assertTrue(text.indexOf("{start_of_tab}") > text.indexOf("{end_of_verse}"), text)
    }

    @Test
    fun `a picture added from a line goes after it and a press on it opens the sheet that sizes it`() = runAddTest {
        pickedFiles = listOf(ImportedFile(name = "chart.png", bytes = png()))
        onNode(hasContentDescription(LINE)).performTouchInput { click(Offset(CHORD_INSET, height - CHORD_INSET)) }
        openLineAdd()
        tap(hasText(string(Res.string.song_image)) and hasClickAction() and inMenu)
        pickFrom(Res.string.picture_source_files)
        val picture = hasText(string(Res.string.song_details_attachment_picture)) and hasClickAction() and !hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(picture).fetchSemanticsNodes().isNotEmpty() }
        // The picture itself is pressed, which opens its sheet, where a press opens it over the window.
        val image = hasContentDescription(string(Res.string.song_image))
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(picture and image).fetchSemanticsNodes().isNotEmpty() }
        onNode(picture).performTouchInput { click(Offset(30f * density, height - 30f * density)) }
        tap(image and hasClickAction() and hasAnyAncestor(isDialog()))
        // Back is the topmost window's, the viewer's, its sheet staying.
        pressBack()
        waitForIdle()
        tap(hasText(string(Res.string.visual_picture_medium)) and hasClickAction() and hasAnyAncestor(isDialog()))
        // Replace draws another picture on the same line, its size kept.
        val replacement = png(blue = 200)
        pickedFiles = listOf(ImportedFile(name = "other.png", bytes = replacement))
        val replace = string(Res.string.visual_picture_replace)
        tap((hasText(replace) or hasContentDescription(replace)) and hasClickAction() and hasAnyAncestor(isDialog()))
        pickFrom(Res.string.picture_source_files)
        // The text pane shows when the picture picked has arrived.
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(hasAnyAncestor(isDialog())).fetchSemanticsNodes().isEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { libraryName(replacement) in fieldText() }
        save()
        val lines = songFile().readText().lines()
        assertEquals("{image: src=${libraryName(replacement)} width=50%}", lines[lines.indexOf(LINE) + 1], lines.joinToString("\n"))
        assertEquals(1, lines.count { it.startsWith("{image:") }, lines.joinToString("\n"))
    }

    /** Opens the Add of the song end's line, the same as over every part. */
    private fun AppTestScope.openSongEndAdd() {
        onAllNodes(hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inMenu).onLast().performScrollTo().performClick()
        waitForIdle()
    }

    /** Opens the Add of the line typed into, the first of the page. */
    private fun AppTestScope.openLineAdd() {
        onAllNodes((hasText(string(Res.string.visual_add)) or hasContentDescription(string(Res.string.visual_add))) and hasClickAction() and !inMenu)
            .onFirst().performClick()
    }

    /** Saves the working text and waits for the song's file to hold it. */
    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !hasAnyAncestor(isDialog()))
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runAddTest(block: AppTestScope.() -> Unit) = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        scrollPastSongHeading()
        block()
    }

    private companion object {
        const val TITLE = "Campfire add test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_add.cho"
        const val LINE = "[G]Paper boat on the river"
        const val LINE_WORD = "river"
        const val CHORD_INSET = 4f
        val KEYBOARD_HEIGHT = 310.dp
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n$LINE\n{end_of_verse}\n"
    }
}
