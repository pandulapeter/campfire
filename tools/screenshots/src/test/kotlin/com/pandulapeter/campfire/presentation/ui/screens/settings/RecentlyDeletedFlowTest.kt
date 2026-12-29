/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.recently_deleted
import com.pandulapeter.campfire.presentation.resources.recently_deleted_delete_all
import com.pandulapeter.campfire.presentation.resources.recently_deleted_restore
import com.pandulapeter.campfire.presentation.resources.settings_library
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.libraryName
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.png
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals

/** A song deleted by mistake and missed only later: restored from Settings after a restart, then deleted for good. */
@OptIn(ExperimentalTestApi::class)
internal class RecentlyDeletedFlowTest {

    private val picture = png()
    private val pictureName = libraryName(picture)
    private val song = "{title: $TITLE}\n{artist: Campfire Tests}\n{image: src=\"$pictureName\"}\n[C]Words".encodeToByteArray()

    @Test
    fun `a deleted song is restored from Settings after a restart and deleted for good only when asked`() = runAppTest(
        libraryFiles = mapOf("songs/$FILE" to song, "files/$pictureName" to picture),
    ) {
        fun songFile() = File(library, "songs/$FILE")
        deleteSong()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { records().size == 1 && !File(library, "files/$pictureName").exists() }

        restart()
        val row = hasText(string(Res.string.recently_deleted)) and hasClickAction()
        openSettingsCategory(string(Res.string.settings_library))
        awaitNode(row)
        tap(row)
        val restore = hasContentDescription(string(Res.string.recently_deleted_restore)) and hasClickAction()
        awaitNode(restore)
        tap(restore)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { songFile().exists() && records().isEmpty() }
        assertContentEquals(song, songFile().readBytes())
        assertContentEquals(picture, File(library, "files/$pictureName").readBytes())
        // The sheet goes with the last entry, and the row after it.
        awaitNone(restore)
        awaitNone(row)
        restart()

        deleteSong()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { records().size == 1 }
        // The message about the deletion, which would be over the row, goes with the process.
        restart()
        openSettingsCategory(string(Res.string.settings_library))
        awaitNode(row)
        tap(row)
        val deleteAll = hasText(string(Res.string.recently_deleted_delete_all)) and hasClickAction()
        awaitNode(deleteAll)
        tap(deleteAll)
        confirmDelete()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { records().isEmpty() && File(dataDirectory, "editor-draft-images").list().orEmpty().isEmpty() }
        awaitNone(row)
    }

    private fun AppTestScope.deleteSong() {
        tap(hasText(TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_delete_song)) and hasClickAction())
        confirmDelete()
        awaitNode(hasText(string(Res.string.song_editor_undo)) and hasClickAction())
    }

    private fun AppTestScope.confirmDelete() {
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        awaitNode(delete)
        tap(delete)
    }

    private fun AppTestScope.records() = File(dataDirectory, "deleted").list().orEmpty().toList()

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.awaitNone(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Amber Fields"
        const val FILE = "campfire_tests-amber_fields.cho"
    }
}
