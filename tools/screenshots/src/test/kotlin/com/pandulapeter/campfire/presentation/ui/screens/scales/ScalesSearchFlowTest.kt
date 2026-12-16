/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.scales

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.scale_dorian
import com.pandulapeter.campfire.presentation.resources.scales_diagram
import com.pandulapeter.campfire.presentation.resources.scales_search_heading
import com.pandulapeter.campfire.presentation.resources.scales_search_no_scale
import com.pandulapeter.campfire.presentation.resources.scales_sheet_title
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openScales
import com.pandulapeter.campfire.screenshots.runAppTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
internal class ScalesSearchFlowTest {

    @Test
    fun `a search led by a note lists its scales on that note, and one matching nothing says so`() = runAppTest {
        openScales()
        onNode(hasSetTextAction()).performTextInput("D dorian")
        awaitNode(hasText(text(Res.string.scales_search_heading, "dorian", "D")))
        val title = text(Res.string.scales_sheet_title, "D", string(Res.string.scale_dorian))
        awaitNode(hasContentDescription(text(Res.string.scales_diagram, title, ""), substring = true))

        onNode(hasSetTextAction()).performTextClearance()
        onNode(hasSetTextAction()).performTextInput(NOTHING)
        awaitNode(hasText(text(Res.string.scales_search_no_scale, NOTHING)))
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val NOTHING = "zzqx"
    }
}
