/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.pickers

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.HOME_ON_THE_RANGE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test

/** The song picker of a setlist, searched: a song found by part of its title is ticked into the setlist's file. */
@OptIn(ExperimentalTestApi::class)
internal class SongPickerFlowTest {

    @Test
    fun `a song found by searching the picker is ticked into the setlist`() = runAppTest(setlists = listOf(DATED_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        val chooseSongs = hasText(string(Res.string.setlists_choose_songs)) and hasClickAction()
        awaitNode(chooseSongs)
        tap(chooseSongs)

        val search = hasSetTextAction() and hasAnyAncestor(isDialog())
        awaitNode(search)
        onNode(search).performTextInput(QUERY)
        val found = hasText(HOME_TITLE, substring = true) and isOff() and hasAnyAncestor(isDialog())
        awaitNode(found)
        onAllNodes(found).onFirst().performTouchInput { click() }

        waitForLibrary {
            storedSetlist(DATED_SETLIST)["songs"]?.jsonArray.orEmpty().any { it.jsonObject["file"]?.jsonPrimitive?.content == HOME_ON_THE_RANGE }
        }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val HOME_TITLE = "Home on the Range"
        const val QUERY = "range"
    }
}
