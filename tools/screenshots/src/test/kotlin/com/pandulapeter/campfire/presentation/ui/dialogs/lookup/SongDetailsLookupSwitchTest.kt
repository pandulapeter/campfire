/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.lookup

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.data.model.catalogue.CatalogueSearchResults
import com.pandulapeter.campfire.data.model.catalogue.SongCreditsState
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsCandidate
import com.pandulapeter.campfire.data.model.catalogue.SongDetailsQuery
import com.pandulapeter.campfire.data.repository.api.SongDetailsRepository
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.settings_song_details_lookup
import com.pandulapeter.campfire.presentation.resources.song_details_lookup
import com.pandulapeter.campfire.presentation.resources.song_details_lookup_no_results
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.flipFeature
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.flow.flowOf
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings' Online song details switch, which takes the one way to ask the catalogues out of the Edit song details form. */
@OptIn(ExperimentalTestApi::class)
internal class SongDetailsLookupSwitchTest {

    private val searches = mutableListOf<SongDetailsQuery>()

    private val catalogues = module {
        single<SongDetailsRepository> {
            object : SongDetailsRepository {
                override fun searchSongDetails(query: SongDetailsQuery) =
                    flowOf(CatalogueSearchResults<SongDetailsCandidate>(candidates = emptyList(), pending = emptySet(), busy = emptySet(), failed = emptySet()))
                        .also { searches += query }

                override fun loadSongCredits(candidate: SongDetailsCandidate) = flowOf<SongCreditsState>(SongCreditsState.Unavailable)
            }
        }
    }

    @Test
    fun `the form offers the lookup only while it is switched on, and asks no catalogue without it`() = runAppTest(extraFakes = listOf(catalogues)) {
        flipFeature(Res.string.settings_song_details_lookup)
        openAboutTheSongTile(Res.string.song_details_metadata_edit)
        onNode(hasText(string(Res.string.save)) and hasClickAction()).assertExists()
        onNode(lookupButton()).assertDoesNotExist()
        assertEquals(emptyList(), searches)
        // The form, the sheet under it, and the song.
        repeat(3) { pressBack() }

        flipFeature(Res.string.settings_song_details_lookup)
        openAboutTheSongTile(Res.string.song_details_metadata_edit)
        tap(lookupButton())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_details_lookup_no_results))).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(RISING_SUN_TITLE, searches.single().title)
    }

    private fun AppTestScope.lookupButton() = hasContentDescription(string(Res.string.song_details_lookup)) and hasClickAction()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
    }
}
