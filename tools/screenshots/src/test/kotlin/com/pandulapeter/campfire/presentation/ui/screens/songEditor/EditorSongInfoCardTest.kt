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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_details_tags_add
import com.pandulapeter.campfire.presentation.resources.song_editor_preview
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * The card of what the song is, at the head of the editor's Visual pane and of its Preview alike: one line naming the
 * song, its tiles nowhere on the page, that opens the About the song sheet, where every one of them is.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorSongInfoCardTest {

    @Test
    fun `the song’s card is one line on the Visual pane and the Preview that opens the About the song sheet`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor()
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        opensTheSheet("Visual")
        tap(hasText(string(Res.string.song_editor_preview)) and hasClickAction())
        opensTheSheet("Preview")
    }

    /** The card names the song, holds none of the sheet's tiles, and opens the sheet, which is then closed again. */
    private fun AppTestScope.opensTheSheet(pane: String) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasClickLabel(string(Res.string.song_details_song_info))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasClickLabel(string(Res.string.song_details_song_info)) and hasText(TITLE, substring = true)).assertExists("The $pane pane's card did not name the song.")
        onNode(hasText(string(Res.string.song_details_tags_add))).assertDoesNotExist()
        onNode(hasClickLabel(string(Res.string.song_details_song_info))).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.song_details_metadata_edit)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        tap(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.openEditor() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor card test"
        const val SONG_PATH = "songs/campfire_tests-editor_card.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tags: Folk}
            {tempo: 96}

            {start_of_grid: label="Verse"}
            | G . . . | C . . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}
