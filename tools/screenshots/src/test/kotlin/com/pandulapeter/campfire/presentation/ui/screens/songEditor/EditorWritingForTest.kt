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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.instrument_ukulele
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_players
import com.pandulapeter.campfire.presentation.resources.song_editor_players_for
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_section
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Who it’s for, the editor's writing mode: set on the quick buttons, shown on both panes, and followed by what each adds. */
internal class EditorWritingForTest {

    private val inMenu = hasAnyAncestor(isPopup())
    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `an instrument picked from Who it’s for writes the tab and the section added on either pane for its players`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        // The button ends a row that scrolls sideways, past the window's edge.
        onNode(hasContentDescription(string(Res.string.song_editor_players)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        val ukulele = string(Res.string.instrument_ukulele)
        tap(hasText(ukulele) and hasClickAction() and inMenu)
        val setButton = hasContentDescription(text(Res.string.song_editor_players_for, ukulele)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(setButton).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(string(Res.string.song_editor_section_tab)) and hasClickAction() and !inMenu).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        val field = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertTrue("{start_of_tab-ukulele}\n" in field, field)

        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        val add = hasContentDescription(string(Res.string.visual_add_here)) and hasClickAction() and !inMenu and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(add).fetchSemanticsNodes().isNotEmpty() }
        // Who it’s for stands under the song end's line.
        onNode(setButton).performScrollTo()
        onAllNodes(add).onLast().performScrollTo().performClick()
        waitForIdle()
        tap(hasText(string(Res.string.visual_section)) and hasClickAction() and inMenu)
        tap(hasText(string(Res.string.song_editor_section_chorus)) and hasClickAction() and inMenu)
        waitForIdle()
        val file = File(library, SONG_PATH)
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { "{start_of_chorus-ukulele}" in file.readText() }
        assertTrue("{start_of_tab-ukulele}" in file.readText(), file.readText())
    }

    @Test
    fun `an instrument picked on a grid section’s Visual sheet writes the section for its players`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to (SONG + "\n{start_of_grid: Intro}\n| G . . . | C . . . |\n{end_of_grid}\n").encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        val edit = hasContentDescription(text(Res.string.backing_section_edit, "Intro")) and hasClickAction() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(edit).fetchSemanticsNodes().isNotEmpty() }
        onNode(edit).performScrollTo()
        tap(edit)
        val players = hasClickLabel(string(Res.string.song_editor_players)) and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(players).fetchSemanticsNodes().isNotEmpty() }
        onNode(players).performScrollTo()
        tap(players)
        val ukulele = string(Res.string.instrument_ukulele)
        tap(hasText(ukulele) and hasClickAction() and inMenu)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(ukulele) and players).fetchSemanticsNodes().isNotEmpty() }
        pressBack()
        val file = File(library, SONG_PATH)
        val save = hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(save).fetchSemanticsNodes().isNotEmpty() }
        tap(save)
        waitForLibrary { "{start_of_grid-ukulele" in file.readText() }
        assertTrue("{start_of_verse}\n" in file.readText(), "The verse was written for the ukulele too: ${file.readText()}")
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire writing for test"
        const val SONG_PATH = "songs/campfire_tests-editor_writing_for.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[G]Paper [C]boat\n{end_of_verse}\n"
    }
}
