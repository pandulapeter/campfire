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
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.song_details_capo
import com.pandulapeter.campfire.presentation.resources.song_details_dock_key
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_playing_key_error
import com.pandulapeter.campfire.presentation.resources.song_details_shapes_of
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_down
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(keyValue("D")).fetchSemanticsNodes().isNotEmpty() }
        // Two steps up take the field's chords, and the key the stepper names, to E.
        val up = hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()
        repeat(2) { tap(up) }
        waitUntil(timeoutMillis = 10_000L) { "[E]Paper boat [A]on the [B]river [E]home" in fieldText() }
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(keyValue("E")).fetchSemanticsNodes().isNotEmpty() }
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
        onNode(keyValue("E")).assertExists("The stepper does not name the key the chords moved to.")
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
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(keyValue("B")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `the bare label of no key opens the Song defaults, where a key is read leniently and what is none is refused`() = runAppTest(
        libraryFiles = mapOf(WORDS_PATH to WORDS.encodeToByteArray()),
    ) {
        tap(hasText(WORDS_TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasContentDescription(string(Res.string.song_details_dock_key)) and hasClickAction())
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

    @Test
    fun `the first tap on the key after a tempo is typed in the Song defaults goes on typing there`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.replace("\n\n{start", "\n{tempo: 100}\n\n{start").encodeToByteArray()),
    ) {
        openEditor(TITLE)
        tap(keyValue("D"))
        val inSheet = hasAnyAncestor(isDialog())
        tap(hasSetTextAction() and hasContentDescription("BPM", substring = true) and inSheet)
        onNode(hasSetTextAction() and isFocused() and inSheet).performTextInput("132")
        waitForIdle()
        tap(hasSetTextAction() and hasText(string(Res.string.song_editor_insert_key)) and inSheet)
        onNode(hasSetTextAction() and hasText(string(Res.string.song_editor_insert_key)) and inSheet).assertIsFocused()
    }

    @Test
    fun `a key over a capo is named as the shapes, its value opening the Song defaults and its steps moving it alone`() = runAppTest(
        libraryFiles = mapOf(CAPO_PATH to CAPO_SONG.encodeToByteArray()),
    ) {
        openEditor(CAPO_TITLE)
        val capo = string(Res.string.song_details_capo, 2)
        val value = { key: String -> hasContentDescription("$capo, ${text(Res.string.song_details_shapes_of, key)}") and hasClickAction() }
        val up = hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()
        // What the file says about the key is not its name, and stays in the file.
        onNode(value("F♯m")).assertExists()
        onNode(up).assert(hasStateDescription("$capo, ${text(Res.string.song_details_shapes_of, "F♯m")}"))
        tap(up)
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(value("Gm")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("{key: Gm}\n{capo: 2}" in fieldText(), fieldText())
        tap(value("Gm"))
        val inSheet = hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(hasSetTextAction() and hasText(string(Res.string.song_editor_insert_key)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a step names the key it moves to at once rather than once the typing pauses`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor(TITLE)
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(keyValue("D")).fetchSemanticsNodes().isNotEmpty() }
        mainClock.autoAdvance = false
        try {
            repeat(2) { onNode(hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()).performClick() }
            // Fewer frames than the typing's pause lasts, each given the moment the key is read in off the main thread.
            var frames = 0
            while (frames < STEP_FRAMES && onAllNodes(keyValue("E")).fetchSemanticsNodes().isEmpty()) {
                Thread.sleep(READ_MILLIS)
                mainClock.advanceTimeByFrame()
                frames++
            }
            onNode(keyValue("E")).assertExists("The stepper still named the key the steps moved from.")
        } finally {
            mainClock.autoAdvance = true
        }
    }

    @Test
    fun `a key written with more than its name is shown by its name alone here and on song details`() = runAppTest(
        libraryFiles = mapOf(SAID_PATH to SAID_SONG.encodeToByteArray()),
    ) {
        val value = hasContentDescription("${string(Res.string.song_details_capo, 2)}, ${text(Res.string.song_details_shapes_of, "E")}") and hasClickAction()
        openEditor(SAID_TITLE) { onNode(hasContentDescription("E (", substring = true)).assertDoesNotExist() }
        onNode(value).assertExists()
        assertTrue("{key: E (capo 2, sounds in F#)}" in fieldText(), fieldText())
        tap(hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction())
        val moved = hasContentDescription("${string(Res.string.song_details_capo, 2)}, ${text(Res.string.song_details_shapes_of, "F")}") and hasClickAction()
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(moved).fetchSemanticsNodes().isNotEmpty() }
        assertTrue("{key: F (capo 2, sounds in F#)}" in fieldText() && "[F]Paper boat" in fieldText(), fieldText())
        tap(hasContentDescription(string(Res.string.song_editor_transpose_text_down)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { "{key: E (capo 2, sounds in F#)}" in fieldText() }
    }

    @Test
    fun `a key change written in Latin is moved in Latin and back`() = runAppTest(
        libraryFiles = mapOf(LATIN_PATH to LATIN_SONG.encodeToByteArray()),
    ) {
        openEditor(LATIN_TITLE)
        tap(hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { "{key: Mib mayor (x)}" in fieldText() }
        tap(hasContentDescription(string(Res.string.song_editor_transpose_text_down)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { "{key: Re mayor (x)}" in fieldText() }
    }

    @Test
    fun `a capo chart naming the key that sounds is named by the shapes its chords are`() = runAppTest(
        libraryFiles = mapOf(CHART_PATH to CHART_SONG.encodeToByteArray()),
    ) {
        openEditor(CHART_TITLE)
        val shapes = hasContentDescription("${string(Res.string.song_details_capo, 5)}, ${text(Res.string.song_details_shapes_of, "D")}") and hasClickAction()
        waitUntil(timeoutMillis = 10_000L) { onAllNodes(shapes).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.keyValue(key: String) = hasContentDescription(text(Res.string.song_details_key_change, key)) and hasClickAction()

    private fun AppTestScope.openEditor(title: String, onSongOpened: AppTestScope.() -> Unit = {}) {
        tap(hasText(title) and hasClickAction())
        waitForIdle()
        onSongOpened()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        waitUntil(timeoutMillis = 10_000L) { fieldText().isNotEmpty() }
    }

    private companion object {
        /** Frames of 16 ms, together shorter than the typing's pause in the editor. */
        const val STEP_FRAMES = 8
        const val READ_MILLIS = 50L
        const val CAPO_TITLE = "Campfire stepper capo test"
        const val CAPO_PATH = "songs/campfire_tests-editor_stepper_capo.cho"
        const val CAPO_SONG = "{title: $CAPO_TITLE}\n{artist: Campfire Tests}\n{key: F#m}\n{capo: 2}\n\n{start_of_verse}\n[F#m]Paper boat [D]on the [C#m]river [F#m]home\n{end_of_verse}\n"
        const val CHART_TITLE = "Campfire stepper capo chart test"
        const val CHART_PATH = "songs/campfire_tests-editor_stepper_capo_chart.cho"
        const val CHART_SONG = "{title: $CHART_TITLE}\n{artist: Campfire Tests}\n{key: G}\n{capo: 5}\n\n{start_of_verse}\n[D]Paper [G]boat [A]on a [Bm]river [D]drifting [G]to the [A]sea and [D]back\n{end_of_verse}\n"
        const val SAID_TITLE = "Campfire stepper said key test"
        const val SAID_PATH = "songs/campfire_tests-editor_stepper_said_key.cho"
        const val SAID_SONG = "{title: $SAID_TITLE}\n{artist: Campfire Tests}\n{key: E (capo 2, sounds in F#)}\n{capo: 2}\n\n{start_of_verse}\n[E]Paper boat [A]on the [B]river [E]home\n{end_of_verse}\n"
        const val LATIN_TITLE = "Campfire stepper Latin key test"
        const val LATIN_PATH = "songs/campfire_tests-editor_stepper_latin_key.cho"
        const val LATIN_SONG = "{title: $LATIN_TITLE}\n{artist: Campfire Tests}\n{key: C}\n\n[C]Paper boat [G]home\n{key: Re mayor (x)}\n[D]Drifting [A]back\n"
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
