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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.shared_link_mark
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.sharedLinksMirror
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** The link that marks what is shared: on the shared song's card, and on the shared setlist's header, never on the songs it names. */
@OptIn(ExperimentalTestApi::class)
internal class SharedLinkMarkTest {

    @Test
    fun `a shared song and a shared setlist are marked where they are listed, and nothing else is`() = runAppTest(
        setlists = listOf(TWO_SONGS),
        preferenceFiles = mapOf(sharedLinksMirror(HOUSE_OF_THE_RISING_SUN, TWO_SONGS)),
    ) {
        val mark = hasText(string(Res.string.shared_link_mark), substring = true)
        waitUntil { onAllNodes(mark, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(mark, useUnmergedTree = true).assertCountEquals(1)
        onNode(mark and hasText(RISING_SUN_TITLE)).assertExists()

        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        waitUntil { onAllNodes(mark, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(mark, useUnmergedTree = true).assertCountEquals(1)
    }

    private companion object {
        const val TWO_SONGS = "campfire_tests-two_songs.setlist.json"
    }
}
