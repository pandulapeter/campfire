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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performSemanticsAction
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.checklist_hidden
import com.pandulapeter.campfire.presentation.resources.checklist_selected
import com.pandulapeter.campfire.presentation.resources.song_details_tags_manage
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_filter_active
import com.pandulapeter.campfire.presentation.resources.songs_search
import com.pandulapeter.campfire.presentation.resources.songs_select_multiple
import com.pandulapeter.campfire.presentation.resources.songs_selection_actions
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Ticked songs a filter takes off the list, which the next action on the selection still reaches. */
@OptIn(ExperimentalTestApi::class)
internal class HiddenSelectionTest {

    @Test
    fun `ticked songs a filter hides stay counted, tagged, and lead the list once it is cleared`() = runAppTest(
        libraryFiles = mapOf(
            fileOf(FIRST) to song(FIRST, tag = "Ticked", language = "en"),
            fileOf(SECOND) to song(SECOND, tag = "Ticked", language = "en"),
            fileOf(OTHER) to song(OTHER, tag = "Other", language = "hu"),
        ),
    ) {
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasAnyAncestor(hasText(FIRST)))
        tap(hasText(string(Res.string.songs_select_multiple)))
        // The row's own action: its middle can be the language chip under the title, which filters instead.
        onNode(hasText(SECOND) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil { isShown(heading()) }
        assertTrue(!isShown(hiddenHeading()))

        toggleFilter("Other")
        waitUntil { isShown(hiddenHeading()) && !isShown(inList(FIRST)) && !isShown(inList(SECOND)) }
        assertTrue(isShown(inList(OTHER)))

        // An open search has no header, so the Done button says how many are hidden.
        assertTrue(!isShown(hiddenDoneButton()))
        tap(hasContentDescription(string(Res.string.songs_search)) and hasClickAction())
        waitUntil { isShown(hiddenDoneButton()) }
        pressBack()
        waitUntil { !isShown(hiddenDoneButton()) }

        tap(hasContentDescription(string(Res.string.songs_selection_actions)))
        tap(hasText(string(Res.string.song_details_tags_manage)))
        tap(hasText("Easy") and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { listOf(FIRST, SECOND).all { "{tag: Easy}" in File(library, fileOf(it)).readText() } }
        pressBack()
        waitUntil { isShown(hiddenHeading()) }

        toggleFilter("Other")
        waitUntil { isShown(inList(FIRST)) && isShown(inList(OTHER)) }
        assertTrue(isShown(heading()) && !isShown(hiddenHeading()))
        assertTrue(topOf(heading()) < topOf(inList(FIRST)) && topOf(inList(SECOND)) < topOf(inList(OTHER)))
    }

    private fun AppTestScope.heading() = hasText(string(Res.string.checklist_selected, 2), substring = true)

    private fun AppTestScope.hiddenHeading() = heading() and hasText(string(Res.string.checklist_hidden, 2), substring = true)

    private fun AppTestScope.hiddenDoneButton() =
        hasContentDescription(string(Res.string.checklist_hidden, 2), substring = true) and hasClickAction()

    private fun inList(title: String) = hasText(title) and !hasAnyAncestor(isDialog())

    private fun AppTestScope.isShown(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun AppTestScope.topOf(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().first().boundsInRoot.top

    private fun AppTestScope.toggleFilter(label: String) {
        tap(hasContentDescription(string(Res.string.songs_filter)) or hasContentDescription(string(Res.string.songs_filter_active)))
        tap(hasText(label) and hasAnyAncestor(isDialog()))
        pressBack()
        waitUntil { !isShown(isDialog()) }
    }

    private companion object {
        const val FIRST = "Maple Street"
        const val SECOND = "Northern Pines"
        const val OTHER = "Apple Orchard"

        fun fileOf(title: String) = "songs/campfire_tests-${title.lowercase().replace(' ', '_')}.cho"

        fun song(title: String, tag: String, language: String) =
            "{title: $title}\n{artist: Campfire Tests}\n{tag: $tag}\n{meta: language $language}\n[C]A line to sing\n".encodeToByteArray()
    }
}
