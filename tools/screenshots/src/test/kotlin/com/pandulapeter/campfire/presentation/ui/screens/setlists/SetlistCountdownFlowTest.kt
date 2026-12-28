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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_countdown
import com.pandulapeter.campfire.presentation.resources.setlists_countdown_days_ago
import com.pandulapeter.campfire.presentation.resources.setlists_edit_details
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.DATED_SETLIST
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.todayIn
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue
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

    @Test
    fun `a setlist's date is whole beside its countdown at every text size, on a large phone and on a tablet`() {
        for (language in listOf(AppLanguage.ENGLISH, AppLanguage.GREEK)) for (textScale in listOf(1f, 1.3f, 2f)) for (width in listOf(411.dp, 800.dp)) {
            runAppTest(
                window = TestWindow(width = width, height = 900.dp),
                appearance = TestAppearance(language = language, textScale = textScale),
                setlists = listOf(DATED_SETLIST),
            ) {
                val setlist = viewModel.libraryState.setlists.value.single()
                runOnIdle { viewModel.dialogHost.setVisibleDialog(DialogType.EditSetlist(setlist)) }
                val date = hasText("${SETLIST_DAY.year}", substring = true) and SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText)
                awaitNode(date)
                val field = onNode(date).fetchSemanticsNode()
                val text = mutableListOf<TextLayoutResult>().also { val _ = field.config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()
                val room = field.size.width - FIELD_PADDING_AND_ICON
                assertTrue(text.getLineRight(0) <= room, "$SETLIST_DAY takes ${text.getLineRight(0)} of $room, in ${language.id} at $textScale and $width.")
            }
        }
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
        /** An outlined field's padding at its start and the icon button at its end, at a density of one. */
        const val FIELD_PADDING_AND_ICON = 64
        val SETLIST_DAY = LocalDate(2026, 10, 7)
    }
}
