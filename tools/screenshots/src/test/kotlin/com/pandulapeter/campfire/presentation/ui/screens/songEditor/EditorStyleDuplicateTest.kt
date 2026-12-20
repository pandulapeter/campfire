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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_swing_more
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.duplicate_style
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * On a phone a style of the song is duplicated from its style sheet's header, with no Save before it: the copy, named
 * apart and renamed in the name sheet that follows, is the style the sheet edits next, an edit reaching it alone; Save
 * writes both styles in full, the parts still playing the original, and the editor opened after a new start shows both.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorStyleDuplicateTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a style duplicated in its sheet is edited apart from the original and saved beside it`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        window = TestWindow.PHONE,
        platform = ImpersonatedPlatform.ANDROID,
    ) {
        openVisualPane()
        openStyleSheet("Pad")
        tap(hasContentDescription(string(Res.string.duplicate_style)) and hasClickAction() and inSheet)
        // The copy asks for its name at once, the numbered one offered.
        val field = hasSetTextAction() and isFocused() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(field and hasText("Pad 2")).fetchSemanticsNodes().isNotEmpty() }
        onNode(field).performTextReplacement(COPY)
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        val close = hasContentDescription(string(Res.string.close)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(COPY) and inSheet).fetchSemanticsNodes().isNotEmpty() && onAllNodes(close).fetchSemanticsNodes().size == 1
        }
        val swing = hasContentDescription(string(Res.string.backing_swing_more)) and hasClickAction() and inSheet
        onNode(swing).performScrollTo()
        tap(swing)
        tap(close)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val save = hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(save).fetchSemanticsNodes().isNotEmpty() }
        tap(save)
        waitForLibrary { songFile().readText() != SONG }
        val saved = songFile().readText()
        assertEquals(listOf("Pad", COPY), ChordProBacking.stylesIn(saved).map { it.name }, saved)
        assertEquals(ChordProBacking.styleIn(SONG, "Pad"), ChordProBacking.styleIn(saved, "Pad"), saved)
        assertEquals(ChordProBacking.styleIn(SONG, "Pad")?.tracks, ChordProBacking.styleIn(saved, COPY)?.tracks, saved)
        assertNotEquals(0, ChordProBacking.styleIn(saved, COPY)?.swing, saved)
        assertEquals(listOf("Pad"), ChordProGridSections.stylesOf(saved), saved)
        // Started again, the editor holds both.
        restart()
        openEditor()
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { ChordProBacking.stylesIn(fieldText()).size == 2 }
        assertEquals(saved, fieldText())
    }

    private fun AppTestScope.openEditor() {
        val song = hasText(TITLE) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(song).fetchSemanticsNodes().isNotEmpty() }
        tap(song)
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private fun AppTestScope.openVisualPane() {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor style duplicate test"
        const val SONG_PATH = "songs/campfire_tests-editor_style_duplicate.cho"
        const val COPY = "Soft pad"

        /** A song whose chorus plays its one style, Pad, of eighths, so that its swing can be edited. */
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {key: G}
            {x_campfire_start_of_style: label="Pad"}
            {x_campfire_track: bass: R . 5 . R . 5 .}
            {x_campfire_end_of_style}

            {start_of_grid: label="Chorus"}
            {x_campfire_style: Pad}
            | D . . . | G . . . |
            {end_of_grid}
        """.trimIndent() + "\n"
    }
}
