/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songs

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_no_search_results
import com.pandulapeter.campfire.presentation.resources.setlists_search
import com.pandulapeter.campfire.presentation.resources.songs_no_search_results
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test

/**
 * A search that matches nothing, on the songs screen and on the setlists screen: the list says so in place of its items,
 * and emptying the search brings them back.
 */
@OptIn(ExperimentalTestApi::class)
internal class SearchPlaceholderFlowTest {

    @Test
    fun `a search matching no song or setlist says so, and emptying it brings the list back`() = runAppTest(setlists = listOf(SETLIST)) {
        searchFor(Res.string.songs_search)
        waitUntilShown(hasText(string(Res.string.songs_no_search_results)))
        onNode(hasSetTextAction()).performTextClearance()
        waitUntilShown(hasText(RISING_SUN_TITLE) and hasClickAction())
        onNode(hasText(string(Res.string.songs_no_search_results))).assertDoesNotExist()

        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        searchFor(Res.string.setlists_search)
        waitUntilShown(hasText(string(Res.string.setlists_no_search_results)))
        onNode(hasSetTextAction()).performTextClearance()
        waitUntilShown(hasText(SETLIST_TITLE))
        onNode(hasText(string(Res.string.setlists_no_search_results))).assertDoesNotExist()
    }

    private fun AppTestScope.searchFor(search: StringResource) {
        tap(hasContentDescription(string(search)) and hasClickAction())
        onNode(hasSetTextAction()).performTextInput(NOTHING_MATCHES)
    }

    private fun AppTestScope.waitUntilShown(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val SETLIST = "campfire_tests-two_songs.setlist.json"
        const val SETLIST_TITLE = "Two Songs"
        const val NOTHING_MATCHES = "qxzjv"
    }
}
