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
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/**
 * The editor's title, which opens the About the song sheet the way the song details screen's does: the editor's own,
 * holding everything the song says about itself, its tempo and time signature among it.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorTitleTest {

    @Test
    fun `the editor’s title opens the About the song sheet with the song’s tempo`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor()
        val title = hasClickLabel(string(Res.string.song_details_song_info)) and hasText(TITLE, substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(title).fetchSemanticsNodes().isNotEmpty() }
        onNode(title).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.song_details_metadata_edit)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodes(hasText(TEMPO, substring = true) and hasAnyAncestor(isDialog())).onFirst().assertExists("The sheet did not hold the tempo.")
        tap(hasContentDescription(string(Res.string.close)) and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `the editor’s title shows the cover its song names before the title`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray(), COVERED_SONG_PATH to COVERED_SONG.encodeToByteArray()),
        isCoverArtEnabled = true,
    ) {
        openEditor()
        val start = titleStart(TITLE)
        pressBack()
        waitForIdle()
        pressBack()
        waitForIdle()
        openEditor(COVERED_TITLE)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { titleStart(COVERED_TITLE) > start }
    }

    /** Where the editor's title of the song called [title] starts, after the cover the bar may show before it. */
    private fun AppTestScope.titleStart(title: String): Float {
        val node = hasText(title) and hasAnyAncestor(hasClickLabel(string(Res.string.song_details_song_info)))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(node, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        return onAllNodes(node, useUnmergedTree = true).fetchSemanticsNodes().first().boundsInRoot.left
    }

    private fun AppTestScope.openEditor(title: String = TITLE) {
        tap(hasText(title) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor title test"
        const val TEMPO = "96"
        const val SONG_PATH = "songs/campfire_tests-editor_title.cho"
        const val COVERED_TITLE = "Campfire editor cover test"
        const val COVERED_SONG_PATH = "songs/campfire_tests-editor_cover.cho"
        val COVERED_SONG = "{title: $COVERED_TITLE}\n{artist: Campfire Tests}\n{meta: cover https://example.com/cover.jpg}\n\n[G]Down by the [C]water\n"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tags: Folk}
            {tempo: $TEMPO}

            {start_of_grid: label="Verse"}
            | G . . . | C . . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}
