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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** A song card focused from the keyboard in a list whose section header is pinned at its top. */
@OptIn(ExperimentalTestApi::class)
internal class SongListPinnedHeaderFocusTest {

    @Test
    fun `a card reached by Shift+Tab under a pinned header is scrolled clear of it`() = runAppTest(songs = SONGS) {
        onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollBy) { val _ = it(0f, SCROLL_PX) }
        waitForIdle()
        val header = pinnedHeader()
        val cards = onAllNodes(card).fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        // The first card wholly below the header, so that the one before it, which Shift+Tab reaches, lies under it.
        val next = cards.first { it.boundsInRoot.top >= header.bottom }
        assertTrue(cards[cards.indexOf(next) - 1].boundsInRoot.top < header.bottom, "No card lies under the pinned header.")
        onNode(SemanticsMatcher("is the card below the header") { it.id == next.id }).performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        val focused = onNode(isFocused()).fetchSemanticsNode().boundsInRoot
        val pinned = pinnedHeader()
        assertTrue(focused.top >= pinned.bottom, "The focused card, $focused, is under the pinned header, $pinned.")
    }

    /** The section header at the top of the list. */
    private fun AppTestScope.pinnedHeader(): Rect {
        val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
        return onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.boundsInRoot }
            .filter { !it.isEmpty && it.top >= list.top && it.bottom <= list.bottom }
            .minBy { it.top }
    }

    private val card = hasClickAction() and hasText(CARD_ARTIST, substring = true)

    private companion object {
        val SONGS = listOf(
            "campfire_tests-a_long_tune.cho",
            "campfire_tests-a_new_song.cho",
            "campfire_tests-a_second_tune.cho",
            "campfire_tests-a_tune.cho",
            "campfire_tests-the_long_road_north.cho",
            "campfire_tests-the_music_song.cho",
        )
        const val CARD_ARTIST = "Campfire Tests"

        /** Far enough for a card to lie under the pinned header. */
        const val SCROLL_PX = 200f
    }
}
