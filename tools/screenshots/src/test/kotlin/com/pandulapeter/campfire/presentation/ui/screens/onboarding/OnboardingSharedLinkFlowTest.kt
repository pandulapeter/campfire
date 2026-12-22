/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_follow
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.resources.onboarding_welcome_message
import com.pandulapeter.campfire.presentation.ui.state.following.SharedFolder
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** Somebody who meets Campfire through the link a bandmate sent. */
@OptIn(ExperimentalTestApi::class)
internal class OnboardingSharedLinkFlowTest {

    @Test
    fun `a first run opened by a shared link names what waits, and skipping the questions opens it`() {
        val folder = SharedFolder(setlist = SETLIST, "Amber Fields")
        runAppTest(isFirstRun = true, extraFakes = listOf(folder.module())) {
            awaitNode(hasText(string(Res.string.onboarding_welcome_message)))
            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasText(SETLIST, substring = true))
            tap(hasText(string(Res.string.onboarding_skip)) and hasClickAction())
            awaitNode(hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2)))
            awaitNode(hasText(string(Res.string.followed_follow)) and hasClickAction())
        }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SETLIST = "Zenith Night"
        val link = checkNotNull(
            ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"), SETLIST),
        )
    }
}
