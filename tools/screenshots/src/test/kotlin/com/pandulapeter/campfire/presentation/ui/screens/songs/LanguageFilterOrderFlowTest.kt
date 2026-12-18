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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_labels_sorted_alphabetically
import com.pandulapeter.campfire.presentation.resources.songs_labels_sorted_by_usage
import com.pandulapeter.campfire.presentation.resources.songs_languages_none
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals

/** The language filters, sorted by usage and alphabetically, where No language stays last either way. */
@OptIn(ExperimentalTestApi::class)
internal class LanguageFilterOrderFlowTest {

    @Test
    fun `the language filters sorted alphabetically keep No language last, and sorted by usage again after a restart lead with the most used`() = runAppTest(
        libraryFiles = (1..3).associate { song("German $it", "de") } + song("French", "fr") + song("Bare", language = null),
    ) {
        tap(hasContentDescription(string(Res.string.songs_filter)))
        val german = "German"
        val french = "French"
        val none = string(Res.string.songs_languages_none)
        waitUntil { order(german, french, none) == listOf(german, french, none) }

        onAllNodes(hasContentDescription(string(Res.string.songs_labels_sorted_by_usage)) and hasAnyAncestor(isDialog())).onLast().performClick()
        waitUntil { order(german, french, none) == listOf(french, german, none) }

        waitForLibrary { storedPreferences().toString().contains(LabelSortingMode.ALPHABETICAL.id) }
        restart()
        tap(hasContentDescription(string(Res.string.songs_filter)))
        waitUntil { order(german, french, none) == listOf(french, german, none) }

        onAllNodes(hasContentDescription(string(Res.string.songs_labels_sorted_alphabetically)) and hasAnyAncestor(isDialog())).onLast().performClick()
        waitUntil { order(german, french, none) == listOf(german, french, none) }
        assertEquals(listOf(german, french, none), order(german, french, none))
    }

    /** The [labels] as their chips stand in the sheet, read from the top left. */
    private fun AppTestScope.order(vararg labels: String) = labels.sortedWith(
        compareBy<String>({ top(it) }, { left(it) }),
    )

    private fun AppTestScope.chip(label: String) =
        onAllNodes(hasText(label, substring = true) and hasClickAction() and hasAnyAncestor(isDialog())).fetchSemanticsNodes().first().boundsInRoot

    private fun AppTestScope.top(label: String) = chip(label).top

    private fun AppTestScope.left(label: String) = chip(label).left

    private companion object {
        fun song(title: String, language: String?) =
            "songs/campfire_tests-${title.lowercase().replace(' ', '_')}.cho" to
                ("{title: $title}\n{artist: Campfire Tests}\n" + (language?.let { "{meta: language $it}\n" } ?: "") + "[C]A line to sing\n").encodeToByteArray()
    }
}
