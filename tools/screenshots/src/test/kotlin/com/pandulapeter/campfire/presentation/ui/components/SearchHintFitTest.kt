/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chords_search
import com.pandulapeter.campfire.presentation.resources.scales_search
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.openChords
import com.pandulapeter.campfire.screenshots.openScales
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class SearchHintFitTest {

    @Test
    fun `the search hints of the Chords and Scales tabs are whole on the smallest phone at large text in every language`() {
        val cut = APP_LANGUAGES.flatMap { language ->
            listOf(1f, 1.3f).flatMap { textScale ->
                val case = "${language.id} at $textScale"
                buildList {
                    runAppTest(appearance = TestAppearance(language = language, textScale = textScale)) {
                        openChords()
                        if (!textLayout(hasText(string(Res.string.chords_search))).isWhole) add("Chords, $case")
                        onNode(hasScrollToIndexAction()).performScrollToIndex(SCROLLED_ROW)
                        waitForIdle()
                        if (!textLayout(hasText(string(Res.string.chords_search))).isWhole) add("Chords pinned, $case")
                        openScales()
                        if (!textLayout(hasText(string(Res.string.scales_search))).isWhole) add("Scales, $case")
                        onNode(hasScrollToIndexAction()).performScrollToIndex(SCROLLED_ROW)
                        waitForIdle()
                        if (!textLayout(hasText(string(Res.string.scales_search))).isWhole) add("Scales pinned, $case")
                    }
                }
            }
        }
        assertEquals(emptyList(), cut)
    }

    private companion object {
        /** Far enough down for the search field to be pinned beside the floating pill, where its hint has the least room. */
        const val SCROLLED_ROW = 12
    }
}
