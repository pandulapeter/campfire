/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_delete_setlist
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** What is under a deleted setlist or song moves up as one: a section's header never comes apart from what it heads. */
@OptIn(ExperimentalTestApi::class)
internal class RemovalGlideTest {

    @Test
    fun `the setlists under a deleted one glide up with their headers`() = runAppTest(
        // Tall enough for the last setlist's summary under its header.
        window = TestWindow(width = 360.dp, height = 900.dp),
        setlists = listOf("campfire_tests-two_songs.setlist.json", "campfire_tests-an_evening_by_the_fire.setlist.json", "campfire_tests-page_counts.setlist.json"),
    ) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        // Listed as Page Counts, Two Songs, and An Evening by the Fire, the first of them open.
        deleteSecond(menus = hasContentDescription(string(Res.string.setlists_actions)), delete = string(Res.string.setlists_delete_setlist))
        assertGlidesTogether(header = "An Evening by the Fire", headed = "running time")
    }

    @Test
    fun `the sections under a deleted song glide up with their headers`() = runAppTest(
        songs = listOf("campfire_tests-a_tune.cho", "campfire_tests-a_long_tune.cho", "campfire_tests-the_turning_tide.cho"),
    ) {
        deleteSecond(menus = hasContentDescription(string(Res.string.songs_actions)), delete = string(Res.string.songs_delete_song))
        assertGlidesTogether(header = "Traditional American", headed = "Home on the Range (My Western Home)")
    }

    private fun AppTestScope.deleteSecond(menus: SemanticsMatcher, delete: String) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(menus).fetchSemanticsNodes().size > 1 }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        // By place, since a pinned header comes last among the nodes.
        val second = onAllNodes(menus).fetchSemanticsNodes().withIndex().sortedBy { it.value.positionInRoot.y }[1].index
        onAllNodes(menus)[second].performClick()
        waitForIdle()
        tap(hasText(delete) and hasClickAction())
        val confirm = hasText(string(Res.string.delete)) and hasClickAction() and hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(confirm).fetchSemanticsNodes().isNotEmpty() }
        mainClock.advanceTimeBy(SETTLE_MILLIS)
        mainClock.autoAdvance = false
        onNode(confirm).performTouchInput { click() }
    }

    private fun AppTestScope.assertGlidesTogether(header: String, headed: String) {
        val start = topsOf(header).min()
        val gap = topsOf(headed).max() - start
        assertTrue(gap > 0, "$headed is above its header, so it is another one's.")
        val travel = mutableSetOf<Float>()
        // The file is deleted off the test's clock, so the frames are counted from the first that moves.
        val deadline = System.currentTimeMillis() + TIMEOUT_MILLIS
        var movingFrames = 0
        while (movingFrames < GLIDE_FRAMES && System.currentTimeMillis() < deadline) {
            mainClock.advanceTimeByFrame()
            val top = topsOf(header).min()
            assertTrue(abs(topsOf(headed).max() - top - gap) <= ROUNDING, "$headed is ${topsOf(headed).max() - top} px under its header rather than $gap.")
            if (top != start) {
                movingFrames++
                travel += top
            } else {
                Thread.sleep(1)
            }
        }
        assertTrue(travel.size > 5, "$header jumped rather than glided: $travel.")
        mainClock.autoAdvance = true
    }

    /** The tops of every text with [text] in it: a header's is the first, above its cards, which may name their artist too. */
    private fun AppTestScope.topsOf(text: String) = runWithoutImplicitWait {
        onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().map { it.positionInRoot.y }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SETTLE_MILLIS = 1_000L
        const val GLIDE_FRAMES = 40

        /** The header and what it heads are placed on whole pixels, each rounded by itself. */
        const val ROUNDING = 1.5f
    }
}
