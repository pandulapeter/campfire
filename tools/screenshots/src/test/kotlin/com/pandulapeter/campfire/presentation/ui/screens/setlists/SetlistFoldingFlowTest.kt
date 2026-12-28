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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.section_header_collapsed
import com.pandulapeter.campfire.presentation.resources.section_header_expanded
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_duplicate_setlist
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

/**
 * The setlists fold to their headers with one open at a time: the first listed is open on arrival, a header opens its
 * setlist and folds the open one away (as the summary under it does), and the open one's header folds it too, leaving
 * none open.
 */
@OptIn(ExperimentalTestApi::class)
internal class SetlistFoldingFlowTest {

    @Test
    fun `one setlist is open at a time and its header folds it away`() =
        runAppTest(setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST)) { assertOneOpenAtATime() }

    @Test
    fun `read only mode folds the setlists too`() = runAppTest(
        setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) { assertOneOpenAtATime() }

    private fun AppTestScope.assertOneOpenAtATime() {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitHeader(TWO_SONGS_TITLE)
        awaitHeader(EVENING_TITLE)
        val open = if (onAllNodes(header(TWO_SONGS_TITLE, isExpanded = true)).fetchSemanticsNodes().isNotEmpty()) TWO_SONGS_TITLE else EVENING_TITLE
        val folded = if (open == TWO_SONGS_TITLE) EVENING_TITLE else TWO_SONGS_TITLE
        awaitHeader(open, isExpanded = true)
        awaitHeader(folded, isExpanded = false)

        tap(header(folded, isExpanded = false))
        awaitHeader(folded, isExpanded = true)
        awaitHeader(open, isExpanded = false)
        // Home on the Range is in Two Songs alone, so its card is listed only while that setlist is open.
        awaitCount(hasText(HOME_ON_THE_RANGE_TITLE, substring = true), if (folded == TWO_SONGS_TITLE) 1 else 0)

        tap(header(folded, isExpanded = true))
        awaitHeader(folded, isExpanded = false)
        awaitHeader(open, isExpanded = false)
        awaitCount(hasText(HOME_ON_THE_RANGE_TITLE, substring = true), 0)
    }

    @Test
    fun `the summary under a folded header opens its setlist as the header does`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitHeader(TWO_SONGS_TITLE)
        awaitHeader(EVENING_TITLE)
        val folded = if (onAllNodes(header(TWO_SONGS_TITLE, isExpanded = false)).fetchSemanticsNodes().isNotEmpty()) TWO_SONGS_TITLE else EVENING_TITLE
        // Both setlists' songs say how long they take, so the folded one keeps its running time in the summary under its
        // header, which screen readers do not know as a button: pressed by place, under the header's end.
        onNode(header(folded, isExpanded = false)).performTouchInput { click(bottomRight + Offset(-24f, 16f)) }
        awaitHeader(folded, isExpanded = true)
    }

    @Test
    fun `a right click on a setlist’s header opens its menu and leaves it folded`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST)) {
        val folded = foldedSetlist()
        onNode(header(folded, isExpanded = false)).performMouseInput { rightClick(center) }
        awaitCount(hasText(string(Res.string.setlists_duplicate_setlist)), 1)
        awaitHeader(folded, isExpanded = false)
    }

    @Test
    fun `a right click on the summary under a setlist’s header opens its menu too`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST)) {
        val folded = foldedSetlist()
        onNode(header(folded, isExpanded = false)).performMouseInput { rightClick(bottomRight + Offset(-24f, 16f)) }
        awaitCount(hasText(string(Res.string.setlists_duplicate_setlist)), 1)
        awaitHeader(folded, isExpanded = false)
    }

    @Test
    fun `the open setlist’s header goes to its top from inside it and folds it only there`() = runAppTest(setlists = listOf(TWO_SONGS_SETLIST, DATED_SETLIST)) {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitHeader(TWO_SONGS_TITLE)
        awaitHeader(EVENING_TITLE)
        val open = if (onAllNodes(header(TWO_SONGS_TITLE, isExpanded = true)).fetchSemanticsNodes().isNotEmpty()) TWO_SONGS_TITLE else EVENING_TITLE
        // Too short for the open setlist, so that the list scrolls into it and pins its header.
        resizeWindow(360.dp, 260.dp)
        waitForIdle()
        onNode(header(open, isExpanded = true)).performMouseInput {
            moveTo(center)
            scroll(8f)
        }
        waitForIdle()

        tap(header(open, isExpanded = true))
        waitForIdle()
        awaitHeader(open, isExpanded = true)

        tap(header(open, isExpanded = true))
        awaitHeader(open, isExpanded = false)
    }

    /** Opens the Setlists screen and names the setlist it shows folded. */
    private fun AppTestScope.foldedSetlist(): String {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        awaitHeader(TWO_SONGS_TITLE)
        awaitHeader(EVENING_TITLE)
        return if (onAllNodes(header(TWO_SONGS_TITLE, isExpanded = false)).fetchSemanticsNodes().isNotEmpty()) TWO_SONGS_TITLE else EVENING_TITLE
    }

    private fun AppTestScope.header(title: String, isExpanded: Boolean? = null) = (hasText(title) and hasClickAction()).let { matcher ->
        if (isExpanded == null) matcher else matcher and SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            string(if (isExpanded) Res.string.section_header_expanded else Res.string.section_header_collapsed),
        )
    }

    private fun AppTestScope.awaitHeader(title: String, isExpanded: Boolean? = null) = awaitCount(header(title, isExpanded), 1)

    private fun AppTestScope.awaitCount(matcher: SemanticsMatcher, count: Int) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().size == count }

    private companion object {
        const val TWO_SONGS_SETLIST = "campfire_tests-two_songs.setlist.json"
        const val TWO_SONGS_TITLE = "Two Songs"
        const val EVENING_TITLE = "An Evening by the Fire"
        const val HOME_ON_THE_RANGE_TITLE = "Home on the Range"
    }
}
