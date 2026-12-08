/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_groove_another_name
import com.pandulapeter.campfire.presentation.resources.backing_groove_edited
import com.pandulapeter.campfire.presentation.resources.backing_groove_name_taken_title
import com.pandulapeter.campfire.presentation.resources.backing_groove_titled
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.backing_save_as_song
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_style_yours
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songPieces
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songViewport
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Backing screen's grooves in the library: the groove named over the step grid, `*` while it differs from what was
 * picked or saved, kept with the draft through a second start; namesakes in the picker's Yours told apart by their files;
 * Save as new on a name a groove has asking first; and Save as song writing a song drawn with the draft's sections.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingGroovesTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a groove saved is named over the grid and its star is kept through a second start`() = runAppTest {
        openBacking()
        assertTitled(BOOM_CHUCK, isEdited = false)
        editFirstBassStep()
        assertTitled(BOOM_CHUCK, isEdited = true)

        // A built-in is never written over: its Save asks a name.
        openMenuEntry(string(Res.string.save))
        name(MY_GROOVE, confirm = string(Res.string.save))
        waitForLibrary { grooveFiles().any { it.readText().contains("name=\"$MY_GROOVE\"") } }
        assertTitled(MY_GROOVE, isEdited = false)
        waitForLibrary { File(dataDirectory, "preferences/backing-draft-origin.json").takeIf { it.exists() }?.readText()?.contains(".groove") == true }

        val saved = storedBackingDraft()
        onNode(step(string(Res.string.instrument_bass), 2)).performTouchInput { click() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
        assertTitled(MY_GROOVE, isEdited = true)
        waitForLibrary { storedBackingDraft() != saved }

        restart()
        openBacking()
        assertTitled(MY_GROOVE, isEdited = true)
        assertEquals(1, grooveFiles().size)
    }

    @Test
    fun `the picker tells a groove and its conflict copy apart by their file names`() = runAppTest(
        libraryFiles = mapOf(
            "grooves/$SHUFFLE_FILE" to shuffle("x . x . | x . x .").encodeToByteArray(),
            "grooves/$CONFLICT_FILE" to shuffle("x x x . | x x x .").encodeToByteArray(),
        ),
    ) {
        openBacking()
        tap(hasText(BOOM_CHUCK) and hasClickAction() and !inSheet)
        tap(hasText(string(Res.string.backing_style_yours)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SHUFFLE) and hasClickAction() and inSheet).fetchSemanticsNodes().size == 2 }
        onNode(hasText(SHUFFLE_FILE, substring = true) and inSheet).assertExists("The groove is not named by its file beside its copy.")
        tap(hasText(CONFLICT_FILE, substring = true) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertTitled(SHUFFLE, isEdited = false)
        waitForLibrary { File(dataDirectory, "preferences/backing-draft-origin.json").takeIf { it.exists() }?.readText()?.contains("conflict") == true }
    }

    @Test
    fun `Save as new on a name a groove has asks first and Replace writes over that groove`() = runAppTest(
        libraryFiles = mapOf("grooves/$SHUFFLE_FILE" to shuffle("x . x . | x . x .").encodeToByteArray()),
    ) {
        openBacking()
        openMenuEntry(string(Res.string.backing_save_as_new))
        name(SHUFFLE.lowercase(), confirm = string(Res.string.save))
        tap(hasText(string(Res.string.backing_groove_another_name)) and hasClickAction())
        name(SHUFFLE, confirm = string(Res.string.save))
        onNode(hasText(text(Res.string.backing_groove_name_taken_title, SHUFFLE))).assertExists("A name taken was not asked about.")
        tap(hasText(string(Res.string.import_conflicts_replace)) and hasClickAction())
        waitForLibrary { File(library, "grooves/$SHUFFLE_FILE").readText().contains("bass") }
        assertEquals(listOf(SHUFFLE_FILE), grooveFiles().map { it.name })
        assertTitled(SHUFFLE, isEdited = false)
    }

    @Test
    fun `Save as song writes a song drawn with the draft’s sections and leaves the draft as it was`() = runAppTest(
        preferenceFiles = mapOf(
            BACKING_DRAFT_FILE to BackingDraftText.of(bpm = 120, style = null).substringBefore("{start_of_grid}") +
                "{start_of_grid: label=\"$VERSE\"}\n| G . . . | C . . . |\n{end_of_grid}\n\n" +
                "{start_of_grid: label=\"$CHORUS\"}\n| D . . . | G . . . |\n{end_of_grid}\n",
        ),
    ) {
        openBacking()
        val draft = storedBackingDraft()
        openMenuEntry(string(Res.string.backing_save_as_song))
        name(SONG_TITLE, confirm = string(Res.string.create))
        waitForLibrary { File(library, "songs").listFiles().orEmpty().any { it.readText().contains("{title: $SONG_TITLE}") } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { songViewport() != null }
        waitForIdle()
        val pieces = songPieces(songViewport()!!, 0f).map { it.text }
        assertTrue(VERSE in pieces && CHORUS in pieces, "The song does not show the draft's sections: $pieces")
        assertEquals(draft, storedBackingDraft(), "Saving as a song changed the draft.")
    }

    private fun AppTestScope.assertTitled(name: String, isEdited: Boolean) {
        val title = text(if (isEdited) Res.string.backing_groove_edited else Res.string.backing_groove_titled, name)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.editFirstBassStep() {
        onNode(step(string(Res.string.instrument_bass), 1)).performTouchInput { click() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
    }

    private fun AppTestScope.openMenuEntry(title: String) {
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(title) and hasClickAction() and hasAnyAncestor(isPopup()))
    }

    /** Types [name] into the name sheet and confirms it with its [confirm] button. */
    private fun AppTestScope.name(name: String, confirm: String) {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasSetTextAction() and inSheet).performTextReplacement(name)
        tap(hasText(confirm) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isEmpty() }
    }

    private fun AppTestScope.step(track: String, number: Int) =
        hasContentDescription(text(Res.string.backing_track_step, track, number.toString())) and hasClickAction()

    private fun AppTestScope.grooveFiles() = File(library, "grooves").listFiles().orEmpty().filter { it.name.endsWith(".groove") }

    private fun shuffle(kick: String) = "{x_campfire_style: name=\"$SHUFFLE\" time=\"4/4\"}\n{x_campfire_track: kick: $kick}\n"

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val BOOM_CHUCK = "Boom-chuck"
        const val MY_GROOVE = "Campfire groove"
        const val SHUFFLE = "Shuffle"
        const val SHUFFLE_FILE = "Shuffle.groove"
        const val CONFLICT_FILE = "Shuffle (conflicted copy).groove"
        const val VERSE = "Verse"
        const val CHORUS = "Chorus"
        const val SONG_TITLE = "Campfire jam"
    }
}
