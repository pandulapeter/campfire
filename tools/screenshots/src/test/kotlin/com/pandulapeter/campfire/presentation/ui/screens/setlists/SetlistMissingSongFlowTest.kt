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
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_missing_song
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_remove_song
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test

/** A setlist naming a song the library no longer holds: its row stays in place, greyed out, and can still be moved and removed. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistMissingSongFlowTest {

    @Test
    fun `a song missing from the library keeps its row, which moves up and is removed through its menu`() = runAppTest(
        libraryFiles = mapOf("setlists/$SETLIST" to SETLIST_JSON.encodeToByteArray()),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitNode(hasText(MISSING))
        awaitNode(hasText(string(Res.string.setlists_missing_song)))

        openMissingRowMenu()
        tap(hasText(string(Res.string.setlists_move_up)) and hasAnyAncestor(isPopup()))
        waitForLibrary { storedOrder() == listOf(MISSING, HOME_ON_THE_RANGE) }

        // The first row's menu is the missing song's once the rows have followed the file.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { topOf(MISSING) < topOf("Home on the Range") }
        waitForIdle()
        onAllNodes(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction())[0].performClick()
        tap(hasText(string(Res.string.setlists_remove_song)) and hasAnyAncestor(isPopup()))
        tap(hasText(string(Res.string.setlists_remove_song)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { storedOrder() == listOf(HOME_ON_THE_RANGE) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(MISSING)).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.openMissingRowMenu() {
        onAllNodes(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction()).onLast().performClick()
        waitForIdle()
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.topOf(title: String) = onAllNodes(hasText(title, substring = true)).onLast().fetchSemanticsNode().positionInRoot.y

    private fun AppTestScope.storedOrder() =
        storedSetlist(SETLIST)["songs"]?.jsonArray?.map { it.jsonObject.getValue("file").jsonPrimitive.content }.orEmpty()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SETLIST = "campfire_tests-missing_song.setlist.json"
        const val MISSING = "campfire_tests-a_song_since_deleted.cho"
        val SETLIST_JSON = """
            {
                "title": "Missing Song",
                "isArchived": false,
                "songs": [
                    { "file": "$HOME_ON_THE_RANGE", "transposition": 0 },
                    { "file": "$MISSING", "transposition": 0 }
                ]
            }
        """.trimIndent()
    }
}
