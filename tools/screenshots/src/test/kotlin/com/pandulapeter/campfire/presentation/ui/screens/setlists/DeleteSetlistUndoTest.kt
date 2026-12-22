/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_delete_setlist
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Undo of the message about a deleted setlist: the file as it was, what this version does not know of it included. */
@OptIn(ExperimentalTestApi::class)
internal class DeleteSetlistUndoTest {

    @Test
    fun `a deleted setlist comes back as it was with Undo`() = runAppTest(
        libraryFiles = mapOf(
            "songs/a.cho" to "{title: Amber Fields}\nWords".encodeToByteArray(),
            "setlists/$SETLIST" to (
                """{"title": "$TITLE", "description": "By the lake", "date": "2026-12-31", "lights": "low", """ +
                    """"songs": [{"file": "a.cho", "transposition": 3, "tempo": 88, "capo": 2}, {"file": "missing.cho"}]}"""
                ).encodeToByteArray(),
        ),
    ) {
        val file = File(library, "setlists/$SETLIST")
        val before = storedSetlist(SETLIST)
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitNode(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.setlists_delete_setlist)) and hasClickAction())
        val delete = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        awaitNode(delete)
        tap(delete)

        val undo = hasText(string(Res.string.song_editor_undo)) and hasClickAction()
        awaitNode(undo)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { !file.exists() }

        tap(undo)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { file.exists() }
        awaitNode(hasText(TITLE, substring = true) and hasClickAction())
        val after = storedSetlist(SETLIST)
        assertEquals(before, after.filterKeys { it in before })
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "New Year"
        const val SETLIST = "new_year.setlist.json"
    }
}
