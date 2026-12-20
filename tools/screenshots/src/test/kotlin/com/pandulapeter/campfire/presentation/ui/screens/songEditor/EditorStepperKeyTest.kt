/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.song_details_playing_key_error
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The editor's transposition stepper names the key a song's chords are in where the song names none, in the reader's
 * notation, and moves the field's chords, a step back giving the text it started from; with no key to name, it opens the
 * Song defaults to set one.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorStepperKeyTest {

    @Test
    fun `a song naming no key shows the key of its chords on the stepper, whose steps move them`() = runAppTest(libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray())) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText("D")).fetchSemanticsNodes().isNotEmpty() }
        // Two steps up take the field's chords, and the key the stepper names, to E.
        val up = hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()
        repeat(2) { tap(up) }
        waitUntil(timeoutMillis = 10_000L) { "[E]Paper boat [A]on the [B]river [E]home" in fieldText() }
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText("E")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the stepper moves the field’s chords and a step back gives the text it started from`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { fieldText().isNotEmpty() }
        val original = fieldText()
        // Two semitones, so that no step lands on a key spelled with a sharp or a flat.
        repeat(2) { tap(hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()) }
        waitUntil(timeoutMillis = 10_000L) { "[E]Paper boat [A]on the [B]river" in fieldText() }
        onNode(hasText("E")).assertExists("The stepper does not name the key the chords moved to.")
        repeat(2) { tap(hasContentDescription(string(Res.string.song_editor_transpose_text_down)) and hasClickAction()) }
        waitUntil(timeoutMillis = 10_000L) { "[D]Paper boat" in fieldText() }
        assertEquals(original, fieldText())
    }

    @Test
    fun `a song naming no key shows the key of its chords in German notation`() = runAppTest(
        libraryFiles = mapOf(FLAT_SONG_PATH to FLAT_SONG.encodeToByteArray()),
        extraPreferences = mapOf("notation" to JsonPrimitive("german")),
    ) {
        tap(hasText(FLAT_TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        // B flat, which German writes B: the field's B read as the standard B would name another key.
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText("B")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the question mark of no key opens the Song defaults, where a key is read leniently and what is none is refused`() = runAppTest(
        libraryFiles = mapOf(WORDS_PATH to WORDS.encodeToByteArray()),
    ) {
        tap(hasText(WORDS_TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText("?") and hasClickAction())
        val inSheet = hasAnyAncestor(isDialog())
        val keyField = hasSetTextAction() and hasText(string(Res.string.song_editor_insert_key)) and inSheet
        val done = hasText(string(Res.string.done)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(keyField).fetchSemanticsNodes().isNotEmpty() }
        onNode(keyField).performTextReplacement("some key")
        tap(done)
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasText(string(Res.string.song_details_playing_key_error)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and hasText("some key") and inSheet).performTextReplacement("g major")
        tap(done)
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = 10_000L) { "{key: G major}" in fieldText() }
        onNode(hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()).assertIsEnabled()
    }

    private companion object {
        const val TITLE = "Campfire stepper key test"
        const val WORDS_TITLE = "Campfire stepper no key test"
        const val WORDS_PATH = "songs/campfire_tests-editor_stepper_no_key.cho"
        const val WORDS = "{title: $WORDS_TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\nPaper boat on the river\n{end_of_verse}\n"
        const val SONG_PATH = "songs/campfire_tests-editor_stepper_key.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[D]Paper boat [G]on the [A]river [D]home\n" +
            "[Bm]Drifting [G]down to the [A]sea and [D]back\n{end_of_verse}\n"
        const val FLAT_TITLE = "Campfire stepper key flat test"
        const val FLAT_SONG_PATH = "songs/campfire_tests-editor_stepper_key_flat.cho"
        const val FLAT_SONG = "{title: $FLAT_TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[Bb]Paper boat [Eb]on the [F]river [Bb]home\n" +
            "[Gm]Drifting [Eb]down to the [F]sea and [Bb]back\n{end_of_verse}\n"
    }
}
