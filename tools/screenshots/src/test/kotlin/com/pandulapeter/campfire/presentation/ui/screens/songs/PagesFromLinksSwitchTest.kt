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
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.importing.LoadedPage
import com.pandulapeter.campfire.data.repository.api.PageRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.add_songs_tip_paste_hint
import com.pandulapeter.campfire.presentation.resources.add_songs_tip_paste_hint_with_links
import com.pandulapeter.campfire.presentation.resources.page_links_switched_off
import com.pandulapeter.campfire.presentation.resources.page_not_read
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_page_links
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.flipFeature
import com.pandulapeter.campfire.screenshots.runAppTest
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings' Pages from links switch: what the songs list's hint promises of a pasted address, and whether its page is asked for. */
@OptIn(ExperimentalTestApi::class)
internal class PagesFromLinksSwitchTest {

    private val loadedAddresses = mutableListOf<String>()

    private val pages = module {
        single<PageRepository> {
            object : PageRepository {
                override val canLoadPages = true

                override suspend fun load(address: String): LoadedPage {
                    loadedAddresses += address
                    return LoadedPage.NotRead(LoadedPage.NotRead.Reason.UNREADABLE)
                }
            }
        }
    }

    @Test
    fun `an address is read, and its reading promised, only while Pages from links is on`() = runAppTest(extraFakes = listOf(pages)) {
        awaitText(string(Res.string.add_songs_tip_paste_hint_with_links))

        flipFeature(Res.string.settings_page_links)
        awaitText(string(Res.string.add_songs_tip_paste_hint))
        paste()
        awaitText(
            text(
                Res.string.page_links_switched_off,
                string(Res.string.settings_page_links),
                string(Res.string.settings),
                string(Res.string.settings_features),
            )
        )
        assertEquals(emptyList(), loadedAddresses)

        flipFeature(Res.string.settings_page_links)
        awaitText(string(Res.string.add_songs_tip_paste_hint_with_links))
        paste()
        awaitText(string(Res.string.page_not_read))
        assertEquals(listOf(PAGE_ADDRESS), loadedAddresses)
    }

    /** The address as the hint's Paste hands over the clipboard, which the test JVM shares with the machine. */
    private fun AppTestScope.paste() = runOnIdle { viewModel.pastedSongController.newSongFromText(PAGE_ADDRESS) }

    private fun AppTestScope.awaitText(text: String) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private companion object {
        const val PAGE_ADDRESS = "https://chords.example.com/silver-lake"
        const val TIMEOUT_MILLIS = 10_000L
    }
}
