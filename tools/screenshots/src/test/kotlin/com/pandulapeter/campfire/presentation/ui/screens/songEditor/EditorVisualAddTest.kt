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
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.visual_bars
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Add on the editor's Visual pane, one menu wherever it stands: Bars opens the dropdown of names Add bars had and writes
 * the bars named after the part it stands under, and a tab added is typed into as written at once.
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

    private fun AppTestScope.openSongEndAdd() {
        tap(hasText(string(Res.string.visual_add)) and hasClickAction() and !inMenu)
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
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_add_section))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TITLE = "Campfire add test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_add.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper boat on the river\n{end_of_verse}\n"
    }
}
