/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_edit
import com.pandulapeter.campfire.presentation.resources.backing_hidden_note
import com.pandulapeter.campfire.presentation.resources.song_details_dock_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_backing_offer
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Tempo sheet of a song with chords and no chart offers a backing made from them, which opens the editor on Visual
 * with backing added to every section, writing nothing until the editor's Save; with the Backing tracks off it offers none.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingOfferTest {

    @Test
    fun `the Tempo sheet’s backing offer opens the editor with backing added and writes nothing`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        openTempoSheet()
        val offer = hasText(string(Res.string.song_details_tempo_backing_offer))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.backing_add)) and hasClickAction() and hasAnyAncestor(isDialog()))
        // The hidden grid made of the verse's chords heads the Visual pane once the editor added it.
        val hiddenGrid = hasText(string(Res.string.backing_hidden_note))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hiddenGrid).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(SONG, File(library, SONG_PATH).readText())
    }

    @Test
    fun `the Tempo sheet of a song with a chart opens the editor on Visual and writes nothing`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to CHARTED_SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        openTempoSheet()
        tap(hasText(string(Res.string.backing_edit)) and hasClickAction() and hasAnyAncestor(isDialog()))
        // The chart's first bar is a control of the Visual pane alone.
        val bar = hasContentDescription(string(Res.string.backing_bar, 1)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(bar).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(CHARTED_SONG, File(library, SONG_PATH).readText())
    }

    @Test
    fun `with the Backing tracks off the Tempo sheet offers no backing`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = mapOf("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        openTempoSheet()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_details_dock_tempo))).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(
            onAllNodes(hasText(string(Res.string.song_details_tempo_backing_offer))).fetchSemanticsNodes().isEmpty(),
            "The Tempo sheet offered a backing with the Backing tracks off.",
        )
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire backing offer test"
        const val SONG_PATH = "songs/campfire_tests-backing_offer.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tempo: 96}

            {start_of_verse}
            [G]Oh give me a [C]home where the [G]buffalo [D]roam
            {end_of_verse}
        """.trimIndent() + "\n"
        val CHARTED_SONG = SONG + "\n{start_of_grid: Intro}\n| G . . . | C . . . |\n{end_of_grid}\n"
    }
}
