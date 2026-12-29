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

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.api.follow.CheckFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.FollowSharedLinkUseCase
import com.pandulapeter.campfire.domain.api.follow.SetOpenFollowedLinksUseCase
import com.pandulapeter.campfire.domain.api.follow.StageFollowedCopyUseCase
import com.pandulapeter.campfire.domain.api.follow.UnfollowLinkUseCase
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportRequest
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportSource
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate

class FollowedLinksControllerTest {

    private val link = checkNotNull(
        ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"), "Summer"),
    )
    private val key = FollowedName.keyOf(link)
    private val backStack = mutableStateListOf<CampfireDestination>(CampfireDestination.Songs)
    private val openSetlist = MutableStateFlow<String?>(null)
    private val opened = mutableListOf<Set<String>>()
    private val checked = mutableListOf<Set<String>?>()
    private val unfollowed = mutableListOf<String>()
    private var unfollowGate: CompletableDeferred<Unit>? = null
    private val imports = mutableListOf<ImportRequest>()
    private val links = MutableStateFlow(mapOf(key to FollowedLink(link = link, updatedAtEpochMillis = 0, version = null)))
    private var stagedCopy: StagedFile? = StagedFile(name = "copy.zip", size = 10, sha256Hex = null)

    private val setlists = MutableStateFlow(emptyList<Setlist>())

    @Test
    fun `a link shown by a restored screen is held from the start`() = runTest(UnconfinedTestDispatcher()) {
        backStack += details()
        controller()
        assertEquals(setOf(key), opened.last())
    }

    @Test
    fun `a closed screen holds its link until it has slid away`() = runTest(UnconfinedTestDispatcher()) {
        val controller = controller()
        assertEquals(emptySet(), opened.last())
        backStack += details()
        controller.onBackStackChanged()
        assertEquals(setOf(key), opened.last())
        backStack.removeAt(backStack.lastIndex)
        controller.onBackStackChanged()
        assertEquals(setOf(key), opened.last())
        controller.onTransitionEnded()
        assertEquals(emptySet(), opened.last())
    }

    @Test
    fun `a link is asked after as its item is opened and every five minutes while it is on screen`() = runTest(UnconfinedTestDispatcher()) {
        val controller = controller()
        backgroundScope.launch { controller.watchShownLinks() }
        advanceTimeBy(10.minutes)
        assertEquals(emptyList(), checked)

        show { add(details()) }
        assertEquals(listOf<Set<String>?>(setOf(key)), checked)
        advanceTimeBy(5.minutes + 1.seconds)
        assertEquals(2, checked.size)

        show { removeAt(lastIndex) }
        advanceTimeBy(20.minutes)
        assertEquals(2, checked.size)
    }

    @Test
    fun `a link sync brings is downloaded as it arrives and those here before are not`() = runTest(UnconfinedTestDispatcher()) {
        val controller = controller()
        backgroundScope.launch { controller.watchArrivingLinks() }
        assertEquals(emptyList(), checked)

        links.value += "other" to links.value.getValue(key)
        assertEquals(listOf<Set<String>?>(setOf("other")), checked)
    }

    @Test
    fun `the open setlist is on screen only on the setlists screen`() = runTest(UnconfinedTestDispatcher()) {
        val controller = controller()
        openSetlist.value = FollowedName(key, "summer.setlist.json").toString()
        backgroundScope.launch { controller.watchShownLinks() }
        assertEquals(emptyList(), checked)
        show { add(CampfireDestination.Setlists) }
        assertEquals(listOf<Set<String>?>(setOf(key)), checked)
        openSetlist.value = "mine.setlist.json"
        advanceTimeBy(20.minutes)
        assertEquals(1, checked.size)
    }

    @Test
    fun `a saved copy goes through the import as the link it came from`() = runTest(UnconfinedTestDispatcher()) {
        controller().saveCopy(key)
        val request = imports.single()
        assertEquals(link.importKey, request.sharedLinkKey)
        val source = assertIs<ImportSource.SharedLink>(request.source)
        assertEquals(link, source.link)
        assertEquals(stagedCopy, source.file?.staged)
    }

    @Test
    fun `a copy that cannot be read says so and imports nothing`() = runTest(UnconfinedTestDispatcher()) {
        stagedCopy = null
        val messages = MessageSink(backgroundScope)
        controller(messages).saveCopy(key)
        assertTrue(imports.isEmpty())
        assertEquals(listOf<Message>(Message.ImportFailed), messages.messageQueue.value.map { it.value })
    }

    @Test
    fun `unfollowing lets the link go`() = runTest(UnconfinedTestDispatcher()) {
        controller().unfollow(key)
        assertEquals(listOf(key), unfollowed)
    }

    @Test
    fun `an app closing waits for an unfollow under way`() = runTest(UnconfinedTestDispatcher()) {
        val gate = CompletableDeferred<Unit>().also { unfollowGate = it }
        val messages = MessageSink(backgroundScope)
        controller(messages).unfollow(key)
        val exit = launch { messages.awaitWrites() }
        assertFalse(exit.isCompleted)
        gate.complete(Unit)
        assertTrue(exit.isCompleted)
        assertEquals(listOf(key), unfollowed)
    }

    @Test
    fun `a song of a followed setlist asks about the setlist and one followed alone about itself`() = runTest(UnconfinedTestDispatcher()) {
        val controller = controller()
        val song = song(FollowedName(key, "a.cho").toString())
        assertEquals(DialogType.Unfollow(key = key, title = "A song", isSetlist = false), controller.unfollowQuestionOf(song))
        setlists.value = listOf(setlist("mine.setlist.json", "Mine"), setlist(FollowedName(key, "summer.setlist.json").toString(), "Summer"))
        assertEquals(DialogType.Unfollow(key = key, title = "Summer", isSetlist = true), controller.unfollowQuestionOf(song))
        assertNull(controller.unfollowQuestionOf(song("a.cho")))
    }

    private fun song(fileName: String) = Song(
        fileName = fileName, title = "A song", artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0, size = 0,
    )

    private fun setlist(fileName: String, title: String) =
        Setlist(fileName = fileName, title = title, description = "", date = LocalDate(2026, 12, 22), isArchived = false, entries = emptyList(), size = 0)

    private fun show(change: MutableList<CampfireDestination>.() -> Unit) {
        backStack.change()
        Snapshot.sendApplyNotifications()
    }

    private fun details() = CampfireDestination.SongDetails(
        songFileNames = listOf(FollowedName(key, "a.cho").toString()),
        setlistFileName = null,
        initialIndex = 0,
    )

    private fun TestScope.controller(messageSink: MessageSink = MessageSink(backgroundScope)) = FollowedLinksController(
        scope = backgroundScope,
        useCases = FollowedLinksUseCases(
            follow = object : FollowSharedLinkUseCase {
                override suspend fun invoke(link: SharedLink.CloudCopy, file: StagedFile) = false
            },
            unfollow = object : UnfollowLinkUseCase {
                override suspend fun invoke(key: String) {
                    unfollowGate?.await()
                    unfollowed += key
                }
            },
            check = object : CheckFollowedLinksUseCase {
                override suspend fun invoke(keys: Set<String>?) {
                    checked += keys
                }
            },
            setOpen = object : SetOpenFollowedLinksUseCase {
                override suspend fun invoke(keys: Set<String>) {
                    opened += keys
                }
            },
            stageCopy = object : StageFollowedCopyUseCase {
                override suspend fun invoke(key: String) = stagedCopy
            },
        ),
        links = links,
        setlists = setlists,
        backStack = backStack,
        openSetlistFileName = { openSetlist },
        messageSink = messageSink,
        enqueueImport = { imports += it },
    )
}
