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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.clipboard_not_campfire_link
import com.pandulapeter.campfire.presentation.resources.onboarding_clipboard_link_open
import com.pandulapeter.campfire.presentation.resources.onboarding_clipboard_link_question
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_skip
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardLinkReader
import com.pandulapeter.campfire.presentation.ui.platform.ClipboardText
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openOnboardingLastPage
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test

/** An iPhone's clipboard after the landing page, seeming to hold an address that turns out to be no Campfire link. */
private object OtherLinkClipboard : ClipboardLinkReader {
    override suspend fun hasProbableLink() = true

    override suspend fun read() = ClipboardText.Text("https://example.com/not-a-song")
}

@OptIn(ExperimentalTestApi::class)
internal class OnboardingClipboardLinkFlowTest {

    @Test
    fun `the last page offers the link the clipboard seems to hold, and taking it says when it is no Campfire link`() =
        runAppTest(isFirstRun = true) {
            // As the iOS shell asks at its start.
            runOnIdle { viewModel.firstRunController.offerClipboardLink(OtherLinkClipboard) }
            openOnboardingLastPage()
            awaitText(string(Res.string.onboarding_clipboard_link_question))
            tap(hasText(string(Res.string.onboarding_clipboard_link_open)) and hasClickAction())
            awaitText(string(Res.string.clipboard_not_campfire_link))
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
                onAllNodes(hasText(string(Res.string.onboarding_clipboard_link_question))).fetchSemanticsNodes().isEmpty()
            }
        }

    @Test
    fun `skipping from a page before the last offers the link once more`() = runAppTest(isFirstRun = true) {
        runOnIdle { viewModel.firstRunController.offerClipboardLink(OtherLinkClipboard) }
        tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
        tap(hasText(string(Res.string.onboarding_skip)) and hasClickAction())
        awaitText(string(Res.string.onboarding_clipboard_link_question))
        tap(hasText(string(Res.string.onboarding_clipboard_link_open)) and hasClickAction())
        awaitText(string(Res.string.clipboard_not_campfire_link))
    }

    private fun AppTestScope.awaitText(text: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
