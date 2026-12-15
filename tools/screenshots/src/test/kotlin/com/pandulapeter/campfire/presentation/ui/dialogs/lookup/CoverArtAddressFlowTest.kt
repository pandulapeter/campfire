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
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cover_art_address
import com.pandulapeter.campfire.presentation.resources.cover_art_address_failed
import com.pandulapeter.campfire.presentation.resources.cover_art_address_hint
import com.pandulapeter.campfire.presentation.resources.songs_clear
import com.pandulapeter.campfire.presentation.resources.cover_art_address_mode
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.openCoverSearch
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * A cover named by its web address in the cover sheet: the preview says when no image loads from the address (the test is
 * offline), asks for one once the field is cleared, and Save writes a typed address into the song all the same.
 */
@OptIn(ExperimentalTestApi::class)
internal class CoverArtAddressFlowTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a cleared and retyped address that loads nothing is still saved as the song's cover`() = runAppTest(isCoverArtEnabled = true) {
        openCoverSearch()
        tap(hasText(string(Res.string.cover_art_address_mode)) and hasClickAction() and inSheet)
        // The demo song's own address loads nothing offline, and Clear brings back the hint.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.cover_art_address_failed))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.songs_clear)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.cover_art_address_hint))).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and hasText(string(Res.string.cover_art_address)) and inSheet).performTextInput(ADDRESS)
        val save = hasText(string(Res.string.save)) and hasClickAction() and isEnabled() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(save).fetchSemanticsNodes().isNotEmpty() }
        tap(save)
        waitForLibrary { ADDRESS in houseSong() }
        assertTrue(ADDRESS in houseSong())
    }

    private fun AppTestScope.houseSong() = File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val ADDRESS = "https://covers.example.com/rising-sun.jpg"
    }
}
