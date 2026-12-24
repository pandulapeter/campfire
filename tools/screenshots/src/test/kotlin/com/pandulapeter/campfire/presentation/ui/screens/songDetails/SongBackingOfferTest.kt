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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_hidden_note
import com.pandulapeter.campfire.presentation.resources.import_report_edit
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer_dismiss
import com.pandulapeter.campfire.presentation.resources.song_details_backing_offer_partial
import com.pandulapeter.campfire.presentation.resources.song_editor_backing_made
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import com.pandulapeter.campfire.screenshots.textLayout
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A song with chords and no backing opens with a card offering one made from them, however it is read, until the card is
 * put away, which is for good: its Open in the editor opens the editor on Visual with backing added to every section, saying
 * so and writing nothing until the editor's Save; with the Backing tracks off there is no card. A song whose backing leaves sections out
 * is offered the rest.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongBackingOfferTest {

    @Test
    fun `the card’s button opens the editor with backing added - says so - and writes nothing`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.import_report_edit)) and hasClickAction())
        // The hidden grid made of the verse's chords heads the Visual pane once the editor added it.
        val hiddenGrid = hasText(string(Res.string.backing_hidden_note))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hiddenGrid).fetchSemanticsNodes().isNotEmpty() }
        // The player wrote nothing yet, so the editor says what it made before asking on the way out whether to keep it.
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.song_editor_backing_made))).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(SONG, File(library, SONG_PATH).readText())
    }

    @Test
    fun `the card closed is gone for good and the song under it is written nothing`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.song_details_backing_offer_dismiss)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isEmpty() }
        waitForLibrary { storedPreferences()["isBackingOfferDismissed"]?.jsonPrimitive?.content == "true" }
        assertEquals(SONG, File(library, SONG_PATH).readText())
        restart()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(TITLE)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(offer()).fetchSemanticsNodes().isEmpty(), "The card closed came back at the next start.")
    }

    @Test
    fun `a song turned by the column opens with the card`() = runAppTest(
        window = TestWindow.PHONE,
        pageTurn = PageTurn.COLUMN,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a song scrolled in one column opens with the card`() = runAppTest(
        window = TestWindow.PHONE,
        songLayout = SongLayout.CONTINUOUS,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a song whose backing leaves a section out is offered the rest and the card’s button adds it`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to PARTLY_BACKED.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        val partial = hasText(string(Res.string.song_details_backing_offer_partial))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(partial).fetchSemanticsNodes().isNotEmpty() }
        tap(hasText(string(Res.string.import_report_edit)) and hasClickAction())
        val hiddenGrid = hasText(string(Res.string.backing_hidden_note))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hiddenGrid).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(PARTLY_BACKED, File(library, SONG_PATH).readText())
    }

    @Test
    fun `the card over a song read from the left reads from the right in a language written so`() = runAppTest(
        window = TestWindow.PHONE,
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(offer()).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(LayoutDirection.Rtl, textLayout(offer()).layoutInput.layoutDirection)
    }

    @Test
    fun `with the Backing tracks off no backing is offered`() = runAppTest(
        window = TestWindow.PHONE,
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
        extraPreferences = OFFER_OPEN + ("areBackingTracksEnabled" to JsonPrimitive(false)),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText("home", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(offer()).fetchSemanticsNodes().isEmpty(), "A backing was offered with the Backing tracks off.")
    }

    private fun AppTestScope.offer() = hasText(string(Res.string.song_details_backing_offer))

    private companion object {
        val OFFER_OPEN = mapOf("isBackingOfferDismissed" to JsonPrimitive(false))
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
        val PARTLY_BACKED = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tempo: 96}

            {start_of_grid: label="Intro"}
            | G | C | G | D |
            {end_of_grid}

            {start_of_verse}
            [Em]Oh give me a [Am]home where the [Em]buffalo [B7]roam
            {end_of_verse}
        """.trimIndent() + "\n"
    }
}
