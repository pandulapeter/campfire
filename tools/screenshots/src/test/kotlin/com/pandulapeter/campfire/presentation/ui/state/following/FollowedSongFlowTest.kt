/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.following

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_already
import com.pandulapeter.campfire.presentation.resources.followed_follow
import com.pandulapeter.campfire.presentation.resources.followed_save_copy
import com.pandulapeter.campfire.presentation.resources.followed_unfollow
import com.pandulapeter.campfire.presentation.resources.import_preview_import
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.songs_filter
import com.pandulapeter.campfire.presentation.resources.songs_tags_followed
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.RISING_SUN_TITLE
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.openEditor
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** One song followed from the preview of its import: read, filtered for, and let go. */
@OptIn(ExperimentalTestApi::class)
internal class FollowedSongFlowTest {

    @Test
    fun `a song followed from its preview is read without entering the library, and unfollowed from its own menu`() {
        val folder = SharedFolder(setlist = null, SONG)
        runAppTest(window = TestWindow.PHONE, extraFakes = listOf(folder.module())) {
            val library = libraryFiles()
            follow()
            awaitNode(hasContentDescription(string(Res.string.songs_actions)))
            onAllNodes(hasText(string(Res.string.import_preview_import)) and hasClickAction()).assertCountEquals(0)
            assertEquals(library, libraryFiles())

            tap(hasContentDescription(string(Res.string.songs_actions)))
            awaitNode(hasText(string(Res.string.followed_save_copy)) and hasAnyAncestor(isPopup()))
            onAllNodes(hasText(string(Res.string.songs_edit_song))).assertCountEquals(0)
            tap(hasText(string(Res.string.followed_unfollow)) and hasAnyAncestor(isPopup()))
            tap(hasText(string(Res.string.followed_unfollow)) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.followedLinks.value.isEmpty() }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SONG)).fetchSemanticsNodes().isEmpty() }
            assertEquals(library, libraryFiles())
        }
    }

    @Test
    fun `a followed song’s link opened again offers a copy until the library has one`() {
        val folder = SharedFolder(setlist = null, SONG)
        runAppTest(window = TestWindow.PHONE, extraFakes = listOf(folder.module())) {
            follow()
            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasText(string(Res.string.followed_already)))
            tap(hasText(string(Res.string.followed_save_copy)) and hasClickAction())
            awaitNode(hasText(string(Res.string.import_preview_import)) and hasClickAction())
            tap(hasText(string(Res.string.import_preview_import)) and hasClickAction())
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.songsByFileName.value.values.count { it.title == SONG } == 2 }

            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.messageSink.messageQueue.value.isEmpty() }
            val opening = runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { opening.isCompleted }
            // The import's own message may come only now.
            assertEquals(emptyList(), viewModel.messageSink.messageQueue.value.filterNot { it.value == Message.PreviewedSongImported })
        }
    }

    @Test
    fun `the filter offers Followed, and leaves only what is followed`() {
        val folder = SharedFolder(setlist = null, SONG)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            // The title carries the mark, and what the song says about itself says how its link is doing.
            awaitNode(hasClickLabel(string(Res.string.song_details_song_info)) and hasText(string(Res.string.songs_tags_followed)))
            onNode(hasClickLabel(string(Res.string.song_details_song_info))).performSemanticsAction(SemanticsActions.OnClick)
            awaitNode(hasText("Updated on", substring = true) and hasAnyAncestor(isDialog()))
            pressBack()
            pressBack()
            tap(hasContentDescription(string(Res.string.songs_filter)))
            tap(hasText(string(Res.string.songs_tags_followed)) and hasClickAction() and hasAnyAncestor(isDialog()))
            pressBack()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(RISING_SUN_TITLE)).fetchSemanticsNodes().isEmpty() }
            awaitNode(hasText(SONG) and hasText(string(Res.string.songs_tags_followed)) and hasClickAction())
        }
    }

    @Test
    fun `a followed song’s link opened over unsaved text waits until it is saved and the editor left`() {
        val folder = SharedFolder(setlist = null, SONG)
        runAppTest(window = TestWindow.PHONE, extraFakes = listOf(folder.module())) {
            follow()
            awaitFollowedSongOnTop()
            pressBack()
            openEditor()
            onNode(hasSetTextAction()).performTextInput("\nTyped")
            waitForIdle()
            val opening = runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            waitForIdle()
            assertTrue(viewModel.navigator.backStack.last() is CampfireDestination.SongEditor)
            assertFalse(opening.isCompleted)

            pressBack()
            tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { opening.isCompleted }
            awaitFollowedSongOnTop()
        }
    }

    @Test
    fun `a followed song’s link opened under a dialog opens once that is closed`() {
        val folder = SharedFolder(setlist = null, SONG)
        runAppTest(window = TestWindow.PHONE, extraFakes = listOf(folder.module())) {
            follow()
            awaitFollowedSongOnTop()
            pressBack()
            tap(hasContentDescription(string(Res.string.songs_filter)))
            val opening = runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            waitForIdle()
            assertEquals(CampfireDestination.Songs, viewModel.navigator.backStack.last())
            assertFalse(opening.isCompleted)

            pressBack()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { opening.isCompleted }
            awaitFollowedSongOnTop()
        }
    }

    /** Waited for after [follow] too, whose preview only gives way to the song once the lists hold it. */
    private fun AppTestScope.awaitFollowedSongOnTop() = waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
        (viewModel.navigator.backStack.lastOrNull() as? CampfireDestination.SongDetails)?.songFileNames?.singleOrNull()?.let(FollowedName::isFollowed) == true
    }

    private fun AppTestScope.follow() {
        runOnIdle { viewModel.sharedLinkFollowing.open(link) }
        awaitNode(hasText(string(Res.string.import_preview_import)) and hasClickAction())
        tap(hasText(string(Res.string.followed_follow)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.followedLinks.value.size == 1 }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.libraryFiles() = library.walk().filter { it.isFile }.map { it.relativeTo(library).path }.toSet()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SONG = "Amber Fields"
        val link = checkNotNull(
            ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SONG, "k3jq7abcdz2m5x6y", listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"), SONG),
        )
    }
}
