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
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_countdown
import com.pandulapeter.campfire.presentation.resources.setlists_countdown_days_ago
import com.pandulapeter.campfire.presentation.resources.setlists_edit_details
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.time.Clock

/**
 * A setlist's Countdown, ticked in its details: the summary at the top of the setlist then says how far its day is, and
 * the choice is kept in the setlist's file across a start.
 */
@OptIn(ExperimentalTestApi::class)
internal class SetlistCountdownFlowTest {

    @Test
    fun `a ticked countdown says how many days ago the setlist's day was, across a start`() = runAppTest(setlists = listOf(DATED_SETLIST)) {
        openDatedSetlist()
        tap(hasContentDescription(string(Res.string.setlists_actions)))
        tap(hasText(string(Res.string.setlists_edit_details)) and hasClickAction())
        val countdown = hasText(string(Res.string.setlists_countdown)) and hasClickAction()
        awaitNode(countdown)
        onNode(countdown).performScrollTo()
        tap(countdown)
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { storedSetlist(DATED_SETLIST)["isCountdownShown"]?.jsonPrimitive?.boolean == true }

        // The setlist's day is long past, so its summary counts the days since, whichever day the test runs on.
        val days = SETLIST_DAY.daysUntil(Clock.System.todayIn(TimeZone.currentSystemDefault()))
        val daysAgo = hasText(pluralString(Res.plurals.setlists_countdown_days_ago, days), substring = true)
        awaitNode(daysAgo)

        restart()
        openDatedSetlist()
        awaitNode(daysAgo)
    }

    private fun AppTestScope.openDatedSetlist() {
        tap(hasText(string(Res.string.setlists)) and hasClickAction())
        val setlist = hasText(SETLIST_TITLE, substring = true) and hasClickAction()
        awaitNode(setlist)
        tap(setlist)
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = 10_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val SETLIST_TITLE = "An Evening by the Fire"
        val SETLIST_DAY = LocalDate(2026, 10, 7)
    }
}
