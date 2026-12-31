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

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.asState
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportController
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportReport
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportUseCases
import com.pandulapeter.campfire.presentation.ui.state.importing.LibraryItemToOpen
import com.pandulapeter.campfire.presentation.ui.state.importing.FollowOutcome
import com.pandulapeter.campfire.presentation.ui.state.importing.SONG_LOOKUP_TIMEOUT
import com.pandulapeter.campfire.presentation.ui.state.importing.importSharedLink
import com.pandulapeter.campfire.presentation.ui.state.importing.stage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Where a shared link that arrives is opened, and where one is followed from: the review of its import, and the question
 * asked where the library holds what it brought already.
 *
 * @param downloads What a link followed from that question is downloaded with, its import being over by then.
 * @param shares What the connected account shares itself, whose links are the user's own library and never offered to follow.
 * @param setlists Every setlist and [songsByFileName] every song, the followed ones among them.
 * @param awaitNothingInTheWay Suspends until something may be opened, see `ImportReportState.awaitNothingInTheWay`: over a
 *   dialog, unsaved text, or the onboarding it would be refused or end up under it, and the link would be lost.
 */
class SharedLinkFollowing(
    private val scope: CoroutineScope,
    private val useCases: FollowedLinksUseCases,
    private val downloads: ImportUseCases,
    private val userPreferences: Flow<DataState<UserPreferences>>,
    shares: Flow<List<Share>>,
    private val setlists: Flow<List<Setlist>>,
    private val songsByFileName: Flow<Map<String, Song>>,
    private val importController: ImportController,
    private val awaitNothingInTheWay: suspend () -> Unit,
    private val openLibraryItem: (LibraryItemToOpen) -> Unit,
    private val showDialog: (DialogType) -> Unit,
    private val messageSink: MessageSink,
) {

    /** The keys of the links no Follow is offered for: those followed already, and the user's own. */
    val unfollowableKeys: StateFlow<Set<String>> = combine(userPreferences, shares) { preferences, own ->
        preferences.data?.followedLinks.orEmpty().mapTo(mutableSetOf()) { it.key } + own.map { FollowedName.keyOf(it.link) }
    }.asState(scope, emptySet())

    /** Whether [report] is the review of one shared link that may be followed rather than imported, with [unfollowableKeys]. */
    fun canFollow(report: ImportReport?, unfollowableKeys: Set<String>) =
        (report as? ImportReport.Review)?.followableLink?.let { FollowedName.keyOf(it) !in unfollowableKeys } == true

    /**
     * Opens [link], however it arrived: what it brought where it is followed, which is asked for its latest version at
     * the same time, and otherwise its import ([importSharedLink]). What is followed is never asked about, but where the
     * library has no copy of it, a message offers to save one: importing may be what the link was opened again for.
     *
     * @return Completed once the link has settled.
     */
    fun open(link: SharedLink, isHeldBySender: Boolean = false): Deferred<Unit> {
        if (link !is SharedLink.CloudCopy) return importController.importSharedLink(link, isHeldBySender)
        return scope.async {
            val key = FollowedName.keyOf(link)
            // Only the first link of a start waits here, for the preferences.
            val isFollowed = userPreferences.first { it !is DataState.Loading }.data?.followedLinks.orEmpty().any { it.key == key }
            // Looked up once the way is clear, so that what opens is what the lists hold by then.
            val item = if (isFollowed) awaitNothingInTheWay().let { awaitItem(link) } else null
            if (item == null) {
                importController.importSharedLink(link, isHeldBySender).await()
            } else {
                println("Following: open a link followed already")
                scope.launch { useCases.check(setOf(key)) }
                openLibraryItem(item)
                if (!isCopyInLibrary(item)) messageSink.sendMessage(Message.AlreadyFollowed(key))
            }
        }
    }

    /** Whether the library has something called what the followed [item] is, as a copy saved of it is, changed since or not. */
    private suspend fun isCopyInLibrary(item: LibraryItemToOpen) = when (item) {
        is LibraryItemToOpen.Setlist -> setlists.first().let { setlists ->
            val title = setlists.firstOrNull { it.fileName == item.fileName }?.title
            setlists.any { !FollowedName.isFollowed(it.fileName) && it.title == title }
        }
        is LibraryItemToOpen.Song -> songsByFileName.first().let { songs ->
            val song = songs[item.fileName]
            songs.values.any { !FollowedName.isFollowed(it.fileName) && it.title == song?.title && it.artist == song.artist }
        }
    }

    /** The review's Follow, see [ImportController.followReview]. */
    fun followReview() = importController.followReview(::follow)

    /**
     * Asks whether to follow [link] too, every time it is opened while the library holds all it brings: its import has
     * nothing to review, which is where Follow is offered otherwise.
     */
    fun askToFollowHeld(link: SharedLink.CloudCopy) {
        println("Following: offer to follow a link the library holds")
        showDialog(DialogType.FollowHeldLink(link))
    }

    /** Follows [link] whose import is over, downloading its copy again, and opens what it brought. */
    fun follow(link: SharedLink.CloudCopy) = scope.launch {
        val followed = try {
            when (val download = downloads.downloadSharedLink(link) { _, _ -> }) {
                is ImportDownload.File -> {
                    val copy = download.staged ?: downloads.receiveImportArchive.stage(download.bytes)
                    try {
                        follow(link, copy)
                    } finally {
                        withContext(NonCancellable) { downloads.deleteImportStaging(listOf(copy)) }
                    }
                }
                else -> null
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            println("Following: could not download the link: ${exception.message}")
            null
        }
        if (followed == null) {
            messageSink.sendMessage(Message.FollowFailed)
        } else {
            awaitNothingInTheWay()
            awaitItem(link)?.let(openLibraryItem)
        }
    }

    /** Null where [link] could not be followed, which one the lists are slow to hold is not. */
    private suspend fun follow(link: SharedLink.CloudCopy, copy: StagedFile): FollowOutcome? {
        val isFollowed = useCases.follow(link, copy)
        println("Following: " + if (isFollowed) "follow a ${link.kind.name.lowercase()}" else "the link could not be followed")
        return if (isFollowed) FollowOutcome(awaitItem(link)) else null
    }

    /** What the followed [link] brought, once the lists hold it; null should it never get there. */
    private suspend fun awaitItem(link: SharedLink.CloudCopy): LibraryItemToOpen? {
        val key = FollowedName.keyOf(link)
        return withTimeoutOrNull(SONG_LOOKUP_TIMEOUT) {
            when (link.kind) {
                SharedLinkKind.SETLIST -> setlists.mapNotNull { setlists -> setlists.firstOrNull { FollowedName.parse(it.fileName)?.key == key } }
                    .first().let { LibraryItemToOpen.Setlist(fileName = it.fileName, isArchived = false) }
                SharedLinkKind.SONG -> songsByFileName.mapNotNull { songs -> songs.keys.firstOrNull { FollowedName.parse(it)?.key == key } }
                    .first().let(LibraryItemToOpen::Song)
            }
        }
    }
}
