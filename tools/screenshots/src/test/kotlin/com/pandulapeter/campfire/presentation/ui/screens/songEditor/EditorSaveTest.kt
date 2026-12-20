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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.create
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_attachment
import com.pandulapeter.campfire.presentation.resources.song_editor_prettify
import com.pandulapeter.campfire.presentation.resources.song_editor_revert
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.demoSongText
import com.pandulapeter.campfire.screenshots.runAppTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
internal class EditorSaveTest {

    @Test
    fun `the editor's Save writes the typed line into the song file`() = runAppTest {
        val before = otherSongs()
        openEditor()
        typeLine()
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { TYPED_LINE in houseSong() }
        assertSavedWithTypedLine()
        assertEquals(before, otherSongs())
    }

    @Test
    fun `a line typed into a song with Windows line breaks is saved with them`() = runAppTest {
        val windowsText = houseSong().replace("\n", "\r\n")
        File(songsFolder, HOUSE_OF_THE_RISING_SUN).writeText(windowsText)
        openEditor()
        typeLine()
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { TYPED_LINE.trim() in houseSong() }
        assertEquals(windowsText, houseSong().replaceFirst(TYPED_LINE.replace("\n", "\r\n"), ""))
    }

    @Test
    fun `a chord typed with a flat sign is saved as the file spells it and the field follows`() = runAppTest {
        openEditor()
        onNode(hasSetTextAction()).performTextInput(FLAT_LINE)
        waitForIdle()
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { WRITTEN_FLAT_LINE in houseSong() }
        waitUntil { WRITTEN_FLAT_LINE in onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text }
    }

    @Test
    fun `a file picked with the Attach button is named in the song by Save and kept in the library`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        pickedFiles = listOf(ImportedFile(ATTACHMENT_NAME, ATTACHMENT_BYTES)),
    ) {
        openEditor()
        onNode(hasText(string(Res.string.song_editor_insert_attachment)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        waitUntil(timeoutMillis = EDITOR_TIMEOUT_MILLIS) { ATTACHMENT_NAME in fieldText() }
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { ATTACHMENT_NAME in houseSong() }
        waitForLibrary { File(library, "files").walk().any { it.isFile && it.readBytes().contentEquals(ATTACHMENT_BYTES) } }
    }

    @Test
    fun `Prettify picked from the menu closes the gaps of blank lines, which Save writes`() = runAppTest {
        openEditor()
        // A grid whose shape names more bars to a line than a number holds is put on one line rather than crashing.
        onNode(hasSetTextAction()).performTextInput(GAPPED_LINE + HUGE_GRID)
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction() and !hasAnyAncestor(isPopup()))
        tap(hasText(string(Res.string.song_editor_prettify)) and hasClickAction() and hasAnyAncestor(isPopup()))
        waitUntil { "\n\n\n" !in fieldText() }
        onNodeWithContentDescription(string(Res.string.save)).performClick()
        waitForLibrary { GAPPED_LINE.trim() in houseSong() }
        assertFalse("\n\n\n" in houseSong(), houseSong())
        assertTrue("| C | D | E | F |" in houseSong(), houseSong())
    }

    @Test
    fun `Revert picked from the menu and confirmed puts the saved text back in the field`() = runAppTest {
        openEditor()
        typeLine()
        tap(hasContentDescription(string(Res.string.songs_actions)) and hasClickAction() and !hasAnyAncestor(isPopup()))
        tap(hasText(string(Res.string.song_editor_revert)) and hasClickAction() and hasAnyAncestor(isPopup()))
        tap(hasText(string(Res.string.song_editor_revert)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil { TYPED_LINE !in fieldText() }
        assertTrue(RISING_SUN_TITLE in fieldText(), fieldText())
        assertEquals(demoSongText(HOUSE_OF_THE_RISING_SUN), houseSong())
    }

    @Test
    fun `Ctrl+S saves like the Save button`() = runAppTest {
        val before = otherSongs()
        openEditor()
        typeLine()
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
        waitForLibrary { TYPED_LINE in houseSong() }
        assertSavedWithTypedLine()
        assertEquals(before, otherSongs())
    }

    @Test
    fun `discarding the unsaved changes leaves the file as it was`() = runAppTest {
        val songsBefore = songFileNames()
        openEditor()
        typeLine()
        onNodeWithContentDescription(string(Res.string.close)).performClick()
        onNode(hasText(string(Res.string.song_editor_discard)) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        waitForIdle()
        // A write goes to the disk off the main thread, so a song created afterwards is what tells that a save of the
        // discarded text would have arrived by now.
        onNodeWithContentDescription(string(Res.string.back)).performClick()
        waitForIdle()
        onNodeWithContentDescription(string(Res.string.songs_new_song)).performClick()
        onNode(hasText(string(Res.string.songs_create_song)) and hasClickAction()).performClick()
        onAllNodes(hasSetTextAction())[0].performTextInput(NEW_SONG_TITLE)
        onNodeWithText(string(Res.string.create)).performClick()
        waitForLibrary { songFileNames().size > songsBefore.size }
        assertEquals(demoSongText(HOUSE_OF_THE_RISING_SUN), houseSong())
    }

    /** Opens the house song's editor from Songs, through its details screen's actions. */
    private fun AppTestScope.openEditor() {
        tap(hasText(RISING_SUN_TITLE) and hasClickAction())
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private fun AppTestScope.tap(matcher: SemanticsMatcher) {
        onNode(matcher).performTouchInput { click() }
        waitForIdle()
    }

    /** Types [TYPED_LINE] wherever the field puts it: which line it lands on is not what is tested. */
    private fun AppTestScope.typeLine() {
        onNode(hasSetTextAction()).performTextInput(TYPED_LINE)
        waitForIdle()
    }

    private fun AppTestScope.houseSong() = File(songsFolder, HOUSE_OF_THE_RISING_SUN).readText()

    /** Every song file but the house song, with its text. */
    private fun AppTestScope.otherSongs() = (songFileNames() - HOUSE_OF_THE_RISING_SUN).associateWith { File(songsFolder, it).readText() }

    private fun AppTestScope.assertSavedWithTypedLine() =
        assertEquals(demoSongText(HOUSE_OF_THE_RISING_SUN), houseSong().replaceFirst(TYPED_LINE, ""))
}

private const val RISING_SUN_TITLE = "House of the Rising Sun"
private const val TYPED_LINE = "\nA line typed by a test"
private const val FLAT_LINE = "\n[B♭]A flat typed by a test"
private const val WRITTEN_FLAT_LINE = "[Bb]A flat typed by a test"
private const val ATTACHMENT_NAME = "Chart for the band.pdf"
private val ATTACHMENT_BYTES = "%PDF-1.4 a chart attached by a test".encodeToByteArray()
private const val GAPPED_LINE = "\n\n\n\n\nA line typed after a gap"
private const val HUGE_GRID = "\n{start_of_grid: 2147483647x4}\n| C | D |\n| E | F |\n{end_of_grid}\n"
private const val NEW_SONG_TITLE = "Song from an Editor Test"
