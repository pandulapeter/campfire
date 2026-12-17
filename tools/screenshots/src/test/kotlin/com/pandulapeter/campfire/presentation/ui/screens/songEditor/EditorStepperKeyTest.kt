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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test

/**
 * The editor's transposition stepper names the key a song's chords are in where the song names none, in the reader's notation,
 * and moves the field's chords.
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

    private companion object {
        const val TITLE = "Campfire stepper key test"
        const val SONG_PATH = "songs/campfire_tests-editor_stepper_key.cho"
        const val SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[D]Paper boat [G]on the [A]river [D]home\n" +
            "[Bm]Drifting [G]down to the [A]sea and [D]back\n{end_of_verse}\n"
        const val FLAT_TITLE = "Campfire stepper key flat test"
        const val FLAT_SONG_PATH = "songs/campfire_tests-editor_stepper_key_flat.cho"
        const val FLAT_SONG = "{title: $FLAT_TITLE}\n{artist: Campfire Tests}\n\n{start_of_verse}\n[Bb]Paper boat [Eb]on the [F]river [Bb]home\n" +
            "[Gm]Drifting [Eb]down to the [F]sea and [Bb]back\n{end_of_verse}\n"
    }
}
