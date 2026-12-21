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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** The songs screen's search finding a song by its words, which no title of the demo library holds. */
@OptIn(ExperimentalTestApi::class)
internal class LyricsSearchTest {

    @Test
    fun `a song found by its lyrics shows the line they are in - a word split by a chord included`() = runAppTest {
        tap(hasContentDescription(string(Res.string.songs_search)) and hasClickAction())
        onNode(hasSetTextAction()).performTextInput("discouraging word")
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText("discouraging word", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText("Home on the Range", substring = true) and hasClickAction()).assertExists()
        onNode(hasText(RISING_SUN_TITLE) and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun `what a search looks for is marked in the titles it finds until the search closes`() = runAppTest {
        fun marked() = onNode(hasText(RISING_SUN_TITLE) and hasClickAction()).fetchSemanticsNode().config[SemanticsProperties.Text]
            .flatMap { text -> text.spanStyles.map { text.text.substring(it.start, it.end) } }
        tap(hasContentDescription(string(Res.string.songs_search)) and hasClickAction())
        onNode(hasSetTextAction()).performTextInput("rising s")
        waitUntil(timeoutMillis = 10_000) { marked() == listOf("Rising S") }
        pressBack()
        waitUntil(timeoutMillis = 10_000) { marked().isEmpty() }
    }
}
