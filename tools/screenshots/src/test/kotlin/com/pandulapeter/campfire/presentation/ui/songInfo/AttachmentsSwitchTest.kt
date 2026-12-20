/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_album
import com.pandulapeter.campfire.presentation.resources.song_details_attachments_missing
import com.pandulapeter.campfire.presentation.resources.song_details_info_attachments
import com.pandulapeter.campfire.presentation.resources.song_details_info_links
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_attachment
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_link
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.flipFeature
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Settings' Attachments switch over a song that names one its library lacks and says nothing else of itself: the mark by
 * its title, the About the song sheet's group, the sheet itself in read only mode, and the editor's button go and come
 * back with it, while the song's file keeps naming the attachment through every edit.
 */
@OptIn(ExperimentalTestApi::class)
internal class AttachmentsSwitchTest {

    @Test
    fun `attachments switched off are hidden wherever a song shows them and kept in its file, and are back once switched on`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
        songs = listOf(SONG),
    ) {
        assertAttachmentsShown(true)
        assertSheetOfferedInReadOnlyMode(true)

        flipFeature(Res.string.song_details_info_attachments)
        assertAttachmentsShown(false)
        assertSheetOfferedInReadOnlyMode(false)
        editAlbum()
        assertTrue(ATTACHMENT in songText(), "The edit dropped the attachment: ${songText()}")

        flipFeature(Res.string.song_details_info_attachments)
        assertAttachmentsShown(true)
    }

    /** Opens the song from the list and looks everywhere its attachment, or the way to attach another, is shown. */
    private fun AppTestScope.assertAttachmentsShown(isShown: Boolean) {
        openSong()
        assertShown(hasContentDescription(string(Res.string.song_details_attachments_missing)), isShown)
        openSongInfo()
        assertShown(hasText(string(Res.string.song_details_info_links)), true)
        assertShown(hasText(string(Res.string.song_details_info_attachments)), isShown)
        assertShown(hasText(ATTACHMENT_NAME, substring = true), isShown)
        pressBack()

        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        assertShown(hasText(string(Res.string.song_editor_insert_link)) and hasClickAction(), true)
        assertShown(hasText(string(Res.string.song_editor_insert_attachment)) and hasClickAction(), isShown)
        pressBack()
        pressBack()
    }

    /** Whether read only mode has an About the song sheet for the song, which says nothing but its attachment there. */
    private fun AppTestScope.assertSheetOfferedInReadOnlyMode(isOffered: Boolean) {
        runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(true) }
        openSong()
        assertShown(hasText(TITLE, substring = true), true)
        assertShown(hasClickLabel(string(Res.string.song_details_song_info)) and isEnabled(), isOffered)
        pressBack()
        runOnIdle { viewModel.preferencesController.setPerformanceModeEnabled(false) }
        waitForIdle()
    }

    /** Writes an album into the song from the Edit song details form. */
    private fun AppTestScope.editAlbum() {
        openSong()
        openSongInfo()
        onNode(hasClickLabel(string(Res.string.song_details_metadata_edit))).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        onNode(hasSetTextAction() and hasText(string(Res.string.song_details_album))).performTextReplacement(ALBUM)
        tap(hasText(string(Res.string.save)) and hasClickAction())
        waitForLibrary { ALBUM in songText() }
        waitForIdle()
        repeat(2) { pressBack() }
    }

    private fun AppTestScope.openSong() = tap(hasText(TITLE) and hasClickAction())

    private fun AppTestScope.openSongInfo() {
        onNode(hasClickLabel(string(Res.string.song_details_song_info))).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    private fun AppTestScope.assertShown(matcher: SemanticsMatcher, isShown: Boolean) =
        waitUntil("${matcher.description} is ${if (isShown) "shown" else "hidden"}", timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() == isShown
        }

    private fun AppTestScope.songText() = File(songsFolder, SONG).readText()

    private companion object {
        const val SONG = "campfire_tests-a_missing_recording.cho"
        const val TITLE = "A Missing Recording"
        const val ATTACHMENT_NAME = "Rehearsal"
        const val ATTACHMENT = "{meta: attachment campfire_tests-a_missing_recording.mp3 Rehearsal}"
        const val ALBUM = "Around the Fire"
        const val TIMEOUT_MILLIS = 10_000L
    }
}
