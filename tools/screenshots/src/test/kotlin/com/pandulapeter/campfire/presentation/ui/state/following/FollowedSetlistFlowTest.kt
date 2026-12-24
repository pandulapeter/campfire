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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_already
import com.pandulapeter.campfire.presentation.resources.followed_follow
import com.pandulapeter.campfire.presentation.resources.followed_follow_held_title
import com.pandulapeter.campfire.presentation.resources.followed_keep_copy_only
import com.pandulapeter.campfire.presentation.resources.followed_save_copy
import com.pandulapeter.campfire.presentation.resources.followed_unfollow
import com.pandulapeter.campfire.presentation.resources.followed_unfollow_setlist
import com.pandulapeter.campfire.presentation.resources.import_review_confirm
import com.pandulapeter.campfire.presentation.resources.print_format_link
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_choose_songs
import com.pandulapeter.campfire.presentation.resources.setlists_edit_details
import com.pandulapeter.campfire.presentation.resources.setlists_share
import com.pandulapeter.campfire.presentation.resources.share_or_export
import com.pandulapeter.campfire.presentation.resources.share_stop
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_delete_song
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.songs_tags_followed
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.dsl.module
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** A setlist followed from its link's import review: listed, kept up to date, read only, copied, and let go. */
@OptIn(ExperimentalTestApi::class)
internal class FollowedSetlistFlowTest {

    @Test
    fun `a setlist followed from its link is listed and read without entering the library, and shows the sender's changes`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            val library = libraryFiles()
            follow()
            awaitNode(hasText(FIRST))
            awaitNode(followedHeader())
            assertEquals(library, libraryFiles())

            tap(hasContentDescription(string(Res.string.setlists_actions)) and hasClickAction() and isFirst())
            awaitNode(hasText(string(Res.string.followed_unfollow)))
            onAllNodes(hasText(string(Res.string.setlists_edit_details))).assertCountEquals(0)
            pressBack()
            onAllNodes(hasText(string(Res.string.setlists_choose_songs))).assertCountEquals(0)

            tap(hasText(FIRST) and hasClickAction())
            awaitNode(hasText("Words of $FIRST", substring = true))
            tap(hasContentDescription(string(Res.string.songs_actions)))
            onAllNodes(hasText(string(Res.string.songs_edit_song))).assertCountEquals(0)

            // How the reader plays it is theirs, and outlives the sender's next version.
            val setlistFileName = followedSetlistFileName()
            val songFileName = viewModel.libraryState.knownSetlists.value.single { it.fileName == setlistFileName }.entries.single().songFileName
            runOnIdle {
                viewModel.overrides.stepTransposition(songFileName = songFileName, setlistFileName = setlistFileName, semitones = 2)
                viewModel.preferencesController.toggleSectionFold(songFileName = songFileName, key = "verse")
            }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.overrides.transpositions.value[songFileName, setlistFileName] == 2 }

            // The sender adds a song, which the next start finds.
            folder.songs = listOf(FIRST, SECOND)
            restart()
            tap(hasText(string(Res.string.setlists)) and hasClickAction())
            awaitNode(hasText(SECOND))
            assertEquals(2, viewModel.overrides.transpositions.value[songFileName, setlistFileName])
            assertEquals(library, libraryFiles())
        }
    }

    @Test
    fun `a copy saved of a followed setlist is the library's own, and stays once the link is unfollowed`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            awaitNode(hasText(FIRST))
            pressMenu(string(Res.string.followed_save_copy))
            awaitNode(hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2)))
            // A link followed already offers no second Follow.
            onAllNodes(hasText(string(Res.string.followed_follow)) and hasClickAction()).assertCountEquals(0)
            tap(hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2)))
            waitForLibrary { File(this.library, "setlists").walk().any { it.name.endsWith(".json") && SETLIST in it.readText() } }
            val library = libraryFiles()
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SETLIST) and hasClickAction()).fetchSemanticsNodes().size == 2 }

            runOnIdle { viewModel.setlistsController.revealSetlist(followedSetlistFileName(), isAnimated = false) }
            awaitNode(followedHeader())
            runOnIdle { viewModel.followedLinksController.unfollow(viewModel.libraryState.followedLinks.value.keys.single()) }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SETLIST) and hasClickAction()).fetchSemanticsNodes().size == 1 }
            onAllNodes(followedHeader()).assertCountEquals(0)
            assertEquals(library, libraryFiles())
        }
    }

    @Test
    fun `a followed setlist is passed on by its sender's own link, with no account and no way to stop it`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            awaitNode(hasText(FIRST))
            pressMenu(string(Res.string.share_or_export))
            awaitNode(hasText(string(Res.string.setlists_share)))
            tap(hasText(string(Res.string.print_format_link)) and hasClickAction())
            awaitNode(hasText(link.landingUrl))
            onAllNodes(hasText(string(Res.string.share_stop))).assertCountEquals(0)
        }
    }

    @Test
    fun `unfollowing asks first, and a link opened again while followed opens what it brought`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            awaitNode(hasText(FIRST))
            pressBack()
            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasText(SETLIST) and hasClickAction())
            onAllNodes(hasText(string(Res.string.followed_follow)) and hasClickAction()).assertCountEquals(0)

            pressMenu(string(Res.string.followed_unfollow))
            awaitNode(hasText(string(Res.string.followed_unfollow)) and hasClickAction() and hasAnyAncestor(isDialog()))
            onNode(hasText(SETLIST) and hasClickAction()).assertExists()
            tap(hasText(string(Res.string.followed_unfollow)) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(SETLIST) and hasClickAction()).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun `a song of a followed setlist cannot be deleted, and its menu lets go of the whole setlist instead`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST, SECOND)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            tap(hasText(FIRST) and hasClickAction())
            awaitNode(hasText("Words of $FIRST", substring = true))
            tap(hasContentDescription(string(Res.string.songs_actions)))
            awaitNode(hasText(string(Res.string.followed_unfollow_setlist)) and hasAnyAncestor(isPopup()))
            onAllNodes(hasText(string(Res.string.songs_delete_song))).assertCountEquals(0)
            tap(hasText(string(Res.string.followed_unfollow_setlist)) and hasAnyAncestor(isPopup()))
            // The question names the setlist, not the song it was asked from.
            awaitNode(hasText(SETLIST, substring = true) and hasAnyAncestor(isDialog()))
            tap(hasText(string(Res.string.followed_unfollow)) and hasClickAction() and hasAnyAncestor(isDialog()))
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.songsByFileName.value.keys.none { it.startsWith("followed:") } }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(FIRST)).fetchSemanticsNodes().isEmpty() }
        }
    }

    @Test
    fun `a link whose setlist was imported asks about following it each time it is opened`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2)))
            tap(hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2)))
            awaitNode(hasText(SETLIST) and hasClickAction())
            val library = libraryFiles()

            repeat(2) {
                runOnIdle { viewModel.sharedLinkFollowing.open(link) }
                awaitNode(hasText(string(Res.string.followed_follow_held_title)))
                tap(hasText(string(Res.string.followed_keep_copy_only)) and hasClickAction())
                waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
                assertEquals(emptySet(), viewModel.libraryState.followedLinks.value.keys)
            }

            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasText(string(Res.string.followed_follow_held_title)))
            tap(hasText(string(Res.string.followed_follow)) and hasClickAction() and hasAnyAncestor(isDialog()))
            awaitNode(followedHeader())
            assertEquals(library, libraryFiles())

            // Followed by now, there is nothing left to ask.
            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            waitForIdle()
            onAllNodes(hasText(string(Res.string.followed_follow_held_title))).assertCountEquals(0)
        }
    }

    @Test
    fun `a followed link opened again offers a copy until the library has one`() {
        val folder = SharedFolder(setlist = SETLIST, FIRST)
        runAppTest(extraFakes = listOf(folder.module())) {
            follow()
            awaitNode(followedHeader())
            onAllNodes(hasText(string(Res.string.followed_already))).assertCountEquals(0)

            runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            awaitNode(hasText(string(Res.string.followed_already)))
            tap(hasText(string(Res.string.followed_save_copy)) and hasClickAction())
            val confirm = hasContentDescription(pluralString(Res.plurals.import_review_confirm, 2))
            awaitNode(confirm)
            tap(confirm)
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.libraryState.setlists.value.any { it.title == SETLIST } }
            assertEquals(1, viewModel.libraryState.followedLinks.value.size)

            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.messageSink.messageQueue.value.isEmpty() }
            val opening = runOnIdle { viewModel.sharedLinkFollowing.open(link) }
            waitUntil(timeoutMillis = TIMEOUT_MILLIS) { opening.isCompleted }
            // The import's own message may come only now.
            assertEquals(emptyList(), viewModel.messageSink.messageQueue.value.filterNot { it.value is Message.ImportFinished })
        }
    }

    private fun AppTestScope.follow() {
        runOnIdle { viewModel.sharedLinkFollowing.open(link) }
        awaitNode(hasText(string(Res.string.followed_follow)) and hasClickAction())
        tap(hasText(string(Res.string.followed_follow)) and hasClickAction())
        awaitNode(hasText(SETLIST) and hasClickAction())
    }

    /** Presses [entry] of the followed setlist's menu, whose header is the only one on screen with the mark. */
    private fun AppTestScope.pressMenu(entry: String) {
        tap(hasContentDescription(string(Res.string.setlists_actions)) and hasClickAction() and isFirst())
        tap(hasText(entry) and hasAnyAncestor(isPopup()))
    }

    /** The followed setlist's header, which its mark is read with. */
    private fun AppTestScope.followedHeader() = hasText(SETLIST) and hasText(string(Res.string.songs_tags_followed))

    private fun AppTestScope.followedSetlistFileName() = viewModel.libraryState.knownSetlists.value.single { it.fileName.startsWith("followed:") }.fileName

    /** The topmost menu button, the open setlist's: a followed setlist just revealed is scrolled to the top. */
    private fun AppTestScope.isFirst(): SemanticsMatcher {
        val matcher = hasContentDescription(string(Res.string.setlists_actions)) and hasClickAction()
        val first = onAllNodes(matcher).fetchSemanticsNodes().minBy { it.boundsInRoot.top }.id
        return SemanticsMatcher("is the topmost") { it.id == first }
    }

    private fun AppTestScope.awaitNode(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.libraryFiles() = library.walk().filter { it.isFile }.map { it.relativeTo(library).path }.toSet()

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val SETLIST = "Zenith Night"
        const val FIRST = "Amber Fields"
        const val SECOND = "Copper Creek"
        val link = checkNotNull(
            ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"), SETLIST),
        )
    }
}
