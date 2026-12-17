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

import com.pandulapeter.campfire.presentation.resources.backing_style
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_title
import com.pandulapeter.campfire.presentation.resources.backing_style_another_name
import com.pandulapeter.campfire.presentation.resources.backing_style_built_in
import com.pandulapeter.campfire.presentation.resources.backing_style_name_edited
import com.pandulapeter.campfire.presentation.resources.backing_style_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_style_name
import com.pandulapeter.campfire.presentation.resources.backing_style_name_taken_title
import com.pandulapeter.campfire.presentation.resources.backing_style_yours
import com.pandulapeter.campfire.presentation.resources.backing_style_yours_empty
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_own_name
import com.pandulapeter.campfire.presentation.resources.backing_save_as_new
import com.pandulapeter.campfire.presentation.resources.backing_save_as_song
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_songs_style
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.delete
import com.pandulapeter.campfire.presentation.resources.delete_style
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.import_conflicts_replace
import com.pandulapeter.campfire.presentation.resources.instrument_bass
import com.pandulapeter.campfire.presentation.resources.rename_style
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songPieces
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.songViewport
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Backing screen's styles in the library: the style named over the step grid, `*` while it differs from what was
 * picked or saved, kept with the draft through a second start; namesakes in the picker's Yours told apart by their files;
 * Save as new on a name a style has asking first, and its Ctrl / Cmd + Shift + S; Save as song writing a song drawn
 * with the draft's sections; and New style, from the menu and the picker's header, undone in one step.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingStylesTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `a style saved is named over the grid and its star is kept through a second start`() = runAppTest {
        openBacking()
        assertNamed(BOOM_CHUCK, isEdited = false)
        editFirstBassStep()
        assertNamed(BOOM_CHUCK, isEdited = true)

        // A built-in is never written over: its menu has no Save, and Save as new asks a name.
        openMenuEntry(string(Res.string.backing_save_as_new))
        name(MY_STYLE, confirm = string(Res.string.save))
        waitForLibrary { styleFiles().any { it.readText().contains("label=\"$MY_STYLE\"") } }
        assertNamed(MY_STYLE, isEdited = false)
        waitForLibrary { File(dataDirectory, "preferences/backing-draft-origin.json").takeIf { it.exists() }?.readText()?.contains(".style") == true }

        val saved = storedBackingDraft()
        onNode(step(string(Res.string.instrument_bass), 2)).performTouchInput { longClick() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
        assertNamed(MY_STYLE, isEdited = true)
        waitForLibrary { storedBackingDraft() != saved }

        restart()
        openBacking()
        assertNamed(MY_STYLE, isEdited = true)
        assertEquals(1, styleFiles().size)
    }

    @Test
    fun `the picker tells a style and its conflict copy apart by their file names`() = runAppTest(
        libraryFiles = mapOf(
            "styles/$SHUFFLE_FILE" to shuffle("x . x . | x . x .").encodeToByteArray(),
            "styles/$CONFLICT_FILE" to shuffle("x x x . | x x x .").encodeToByteArray(),
        ),
    ) {
        openBacking()
        tap(hasText(BOOM_CHUCK) and hasClickAction() and !inSheet)
        tap(hasText(string(Res.string.backing_style_yours)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SHUFFLE) and hasClickAction() and inSheet).fetchSemanticsNodes().size == 2 }
        onNode(hasText(SHUFFLE_FILE, substring = true) and inSheet).assertExists("The style is not named by its file beside its copy.")
        tap(hasText(CONFLICT_FILE, substring = true) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertNamed(SHUFFLE, isEdited = false)
        waitForLibrary { File(dataDirectory, "preferences/backing-draft-origin.json").takeIf { it.exists() }?.readText()?.contains("conflict") == true }
    }

    @Test
    fun `a library style is renamed and deleted from its row’s menu on Yours`() = runAppTest {
        openBacking()
        openMenuEntry(string(Res.string.backing_save_as_new))
        name(MY_STYLE, confirm = string(Res.string.save))
        waitForLibrary { styleFiles().size == 1 }
        assertNamed(MY_STYLE, isEdited = false)

        tap(hasText(MY_STYLE) and hasClickAction() and !inSheet)
        // The screen's own menu behind the sheet is "Style actions" too.
        val rowMenu = hasContentDescription(string(Res.string.backing_actions)) and hasClickAction() and inSheet
        tap(rowMenu)
        tap(hasText(string(Res.string.rename_style)) and hasClickAction() and hasAnyAncestor(isPopup()))
        // The picker's search is a field of a sheet too.
        val nameField = hasSetTextAction() and hasText(string(Res.string.backing_style_name)) and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(nameField).fetchSemanticsNodes().isNotEmpty() }
        onNode(nameField).performTextReplacement(RENAMED)
        tap(hasText(string(Res.string.done)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(RENAMED) and hasClickAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertNamed(RENAMED, isEdited = false)
        waitForLibrary { styleFiles().singleOrNull()?.readText()?.contains("label=\"$RENAMED\"") == true }

        tap(rowMenu)
        tap(hasText(string(Res.string.delete_style)) and hasClickAction() and hasAnyAncestor(isPopup()))
        tap(hasText(string(Res.string.delete)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_style_yours_empty)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        waitForLibrary { styleFiles().isEmpty() }
    }

    @Test
    fun `Save as new on a name a style has asks first and Replace writes over that style`() = runAppTest(
        libraryFiles = mapOf("styles/$SHUFFLE_FILE" to shuffle("x . x . | x . x .").encodeToByteArray()),
    ) {
        openBacking()
        openMenuEntry(string(Res.string.backing_save_as_new))
        name(SHUFFLE.lowercase(), confirm = string(Res.string.save))
        tap(hasText(string(Res.string.backing_style_another_name)) and hasClickAction())
        name(SHUFFLE, confirm = string(Res.string.save))
        onNode(hasText(text(Res.string.backing_style_name_taken_title, SHUFFLE))).assertExists("A name taken was not asked about.")
        tap(hasText(string(Res.string.import_conflicts_replace)) and hasClickAction())
        waitForLibrary { File(library, "styles/$SHUFFLE_FILE").readText().contains("bass") }
        assertEquals(listOf(SHUFFLE_FILE), styleFiles().map { it.name })
        assertNamed(SHUFFLE, isEdited = false)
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
        // Only the songs: the temporary file a save is written through is listed too, and gone before it can be read.
        waitForLibrary { File(library, "songs").listFiles().orEmpty().any { it.extension == "cho" && it.readText().contains("{title: $SONG_TITLE}") } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { songViewport() != null }
        waitForIdle()
        val pieces = songPieces(songViewport()!!, 0f).map { it.text }
        assertTrue(VERSE in pieces && CHORUS in pieces, "The song does not show the draft's sections: $pieces")
        assertEquals(draft, storedBackingDraft(), "Saving as a song changed the draft.")
    }

    @Test
    fun `New style from the menu blanks the style and keeps the chart and Undo brings the old style back`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openBackingOnDesktop()
        assertNamed(BOOM_CHUCK, isEdited = false)
        val bassStep = step(string(Res.string.instrument_bass), 1)
        onNode(bassStep).assertExists("The built-in has no bass row.")
        openMenuEntry(string(Res.string.backing_new_style))
        assertNamed(string(Res.string.style_own_name), isEdited = false)
        onNode(bassStep).assertDoesNotExist()
        onNode(hasText(string(Res.string.backing_add_track)) and hasClickAction()).assertExists("A blank style offers no Add track.")
        waitForLibrary { storedBackingDraft()?.contains("label=\"${string(Res.string.style_own_name)}\"") == true }
        assertTrue(storedBackingDraft()!!.contains(BackingDraftText.STARTING_GRID), "A new style changed the chart.")
        assertTrue(storedBackingDraft()!!.contains("{tempo: 120}"), "A new style changed the tempo.")

        // Never confirmed: one undo step brings the style back, as picked.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        assertNamed(BOOM_CHUCK, isEdited = false)
        onNode(bassStep).assertExists("Undo did not bring the style back.")

        // With no origin, Save's key asks the new style a name, its own offered, as Save as new does.
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } } }
        assertNamed(string(Res.string.style_own_name), isEdited = false)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasSetTextAction() and inSheet and hasText(string(Res.string.style_own_name))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `New style in the style picker’s header is there on every tab and closes the sheet`() = runAppTest {
        openBacking()
        tap(hasText(BOOM_CHUCK) and hasClickAction() and !inSheet)
        val newStyle = hasContentDescription(string(Res.string.backing_new_style)) and hasClickAction() and inSheet
        listOf(Res.string.backing_style_yours, Res.string.backing_style_from_songs, Res.string.backing_style_built_in).forEach { tab ->
            tap(hasText(string(tab)) and hasClickAction() and inSheet)
            onNode(newStyle).assertExists("New style is missing from a tab of the picker.")
        }
        tap(newStyle)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertNamed(string(Res.string.style_own_name), isEdited = false)
    }

    @Test
    fun `picking over a changed style asks first and keeps it on Cancel`() = runAppTest {
        openBacking()
        editFirstBassStep()
        assertNamed(BOOM_CHUCK, isEdited = true)
        val question = hasText(string(Res.string.backing_discard_changes_title)) and inSheet
        fun pickFolk() {
            tap(hasText(text(Res.string.backing_style_name_edited, BOOM_CHUCK)) and hasClickAction() and !inSheet)
            tap(hasText(FOLK) and hasClickAction() and inSheet)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(question).fetchSemanticsNodes().isNotEmpty() }
        }

        pickFolk()
        tap(hasText(string(Res.string.cancel)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertNamed(BOOM_CHUCK, isEdited = true)

        pickFolk()
        tap(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and inSheet)
        assertNamed(FOLK, isEdited = false)
    }

    @Test
    fun `Ctrl or Cmd with Shift and S saves the style as new`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        openBackingOnDesktop()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.S) } } }
        name(MY_STYLE, confirm = string(Res.string.save))
        waitForLibrary { styleFiles().any { it.readText().contains("label=\"$MY_STYLE\"") } }
        assertNamed(MY_STYLE, isEdited = false)
    }

    @Test
    fun `read only mode hides the saves and the Yours rows’ menus and leaves the draft editable`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("styles/$SHUFFLE_FILE" to shuffle("x . x . | x . x .").encodeToByteArray()),
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to READ_ONLY_DRAFT),
        extraPreferences = mapOf("isPerformanceModeEnabled" to JsonPrimitive(true)),
    ) {
        openBackingOnDesktop()
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        val inMenu = hasAnyAncestor(isPopup())
        onNode(hasText(string(Res.string.backing_new_style)) and inMenu).assertExists()
        onNode(hasText(string(Res.string.settings_preferences)) and inMenu).assertExists()
        listOf(Res.string.backing_save_as_new, Res.string.backing_save_as_song).forEach { entry ->
            assertTrue(onAllNodes(hasText(string(entry)) and inMenu).fetchSemanticsNodes().isEmpty(), "${string(entry)} is offered in read only mode.")
        }
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inMenu).fetchSemanticsNodes().isEmpty() }

        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.S) } } }
        waitForIdle()
        assertTrue(onAllNodes(hasSetTextAction() and inSheet).fetchSemanticsNodes().isEmpty(), "The key asked for a name in read only mode.")
        assertEquals(listOf(SHUFFLE_FILE), styleFiles().map { it.name })

        onNode(step(string(Res.string.instrument_bass), 1)).performTouchInput { click() }
        waitForLibrary { storedBackingDraft()?.lines()?.any { it.replace(" ", "") == "{x_campfire_track:bass:..5.}" } == true }

        val rowMenu = hasContentDescription(string(Res.string.backing_actions)) and inSheet
        tap(hasText(KICK) and hasClickAction() and !inSheet)
        tap(hasText(string(Res.string.backing_style_yours)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SHUFFLE) and hasClickAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(rowMenu).fetchSemanticsNodes().isEmpty(), "The style picker's Yours row has a menu in read only mode.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        val edit = hasContentDescription(text(Res.string.backing_section_edit, VERSE)) and hasClickAction()
        onNode(edit).performScrollTo()
        tap(edit)
        tap(hasText(string(Res.string.backing_songs_style)) and hasClickAction() and inSheet)
        tap(hasText(string(Res.string.backing_style_yours)) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SHUFFLE) and hasClickAction() and inSheet).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(rowMenu).fetchSemanticsNodes().isEmpty(), "A section's picker's Yours row has a menu in read only mode.")
    }

    /** The Backing screen from the desktop's navigation rail, where the tools are buttons of their own. */
    private fun AppTestScope.openBackingOnDesktop() {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
    }

    /** Waits for the style pill, the one place the style is named, to name [name], `*` beside it where [isEdited]. */
    private fun AppTestScope.assertNamed(name: String, isEdited: Boolean) {
        val shown = if (isEdited) text(Res.string.backing_style_name_edited, name) else name
        val picksStyle = string(Res.string.backing_style)
        val pill = hasText(shown) and SemanticsMatcher("picks the style") { it.config.getOrNull(SemanticsActions.OnClick)?.label == picksStyle }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pill).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun AppTestScope.editFirstBassStep() {
        onNode(step(string(Res.string.instrument_bass), 1)).performTouchInput { longClick() }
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

    private fun AppTestScope.styleFiles() = File(library, "styles").listFiles().orEmpty().filter { it.name.endsWith(".style") }

    private fun shuffle(kick: String) = "{x_campfire_start_of_style: label=\"$SHUFFLE\" time=\"4/4\"}\n{x_campfire_track: kick: $kick}\n{x_campfire_end_of_style}\n"

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val BOOM_CHUCK = "Boom-chuck"
        const val MY_STYLE = "Campfire style"
        const val SHUFFLE = "Shuffle"
        const val FOLK = "Folk"
        const val RENAMED = "Fireside style"
        const val SHUFFLE_FILE = "Shuffle.style"
        const val CONFLICT_FILE = "Shuffle (conflicted copy).style"
        const val VERSE = "Verse"
        const val CHORUS = "Chorus"
        const val SONG_TITLE = "Campfire jam"
        const val KICK = "Kick"
        val READ_ONLY_DRAFT = listOf(
            "{tempo: 120}",
            "{time: 4/4}",
            "{x_campfire_style: $KICK}",
            "{x_campfire_start_of_style: label=\"$KICK\" time=\"4/4\"}",
            "{x_campfire_track: bass: R . 5 .}",
            "{x_campfire_end_of_style}",
            "{start_of_grid: $VERSE}",
            "| G . . . |",
            "{end_of_grid}",
        ).joinToString("\n", postfix = "\n")
    }
}
