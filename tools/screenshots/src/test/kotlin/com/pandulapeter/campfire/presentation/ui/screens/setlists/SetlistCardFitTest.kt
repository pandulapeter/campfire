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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.screenshots.APP_LANGUAGES
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.isWhole
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlin.test.Test
import kotlin.test.assertTrue

/** A setlist row holds a number, a cover, and a drag handle the songs screen's does not all have, so it has the least room. */
@OptIn(ExperimentalTestApi::class)
internal class SetlistCardFitTest {

    @Test
    fun `a setlist row with a cover shows its song’s whole duration at every text size`() {
        listOf(AppLanguage.ENGLISH, AppLanguage.HEBREW).forEach { language ->
            listOf(1f, 1.15f, 1.3f).forEach { textScale ->
                runAppTest(
                    window = TestWindow.PHONE,
                    setlists = listOf("campfire_tests-two_songs.setlist.json"),
                    appearance = TestAppearance(language = language, textScale = textScale),
                    isCoverArtEnabled = true,
                ) {
                    tap(hasText(string(Res.string.setlists)) and hasClickAction())
                    listOf("3:20", "4:27").forEach { duration ->
                        val nodes = onAllNodes(hasText(duration), useUnmergedTree = true).fetchSemanticsNodes()
                        assertTrue(nodes.isNotEmpty(), "${language.id} at $textScale shows no $duration.")
                        nodes.forEach { assertTrue(it.size.width > 0 && it.textLayout.isWhole, "${language.id} at $textScale cuts $duration.") }
                    }
                }
            }
        }
    }

    @Test
    fun `a setlist's running time is whole at a large text size in every language`() = APP_LANGUAGES.forEach { language ->
        runAppTest(
            window = TestWindow.PHONE,
            setlists = listOf("campfire_tests-two_songs.setlist.json"),
            appearance = TestAppearance(language = language, textScale = 2f),
        ) {
            tap(hasText(string(Res.string.setlists)) and hasClickAction())
            assertTrue(textLayout(hasText("7:47", substring = true)).isWhole, "${language.id}: the running time is cut short.")
        }
    }
}
