/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.share

import kotlinx.coroutines.flow.map
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.share.ShareState
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.share.CreateShareResult
import com.pandulapeter.campfire.data.model.share.Share
import com.pandulapeter.campfire.data.model.share.SharingFailure
import com.pandulapeter.campfire.data.model.sync.SyncState
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.asState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The songs and setlists shared as links from the connected account, and the creating, changing, and stopping of shares, for the
 * export screen and Settings alike. All run in the view model's scope rather than a screen's: a share half made when
 * its screen went would leave an uploaded copy behind, and one stopped must stop however the confirmation was left.
 */
class ShareLinkController(
    private val scope: CoroutineScope,
    private val messageSink: MessageSink,
    private val useCases: ShareLinkUseCases,
    syncState: Flow<SyncState>,
) {

    /** Everything shared from the connected account, as this device last saw it, most recently shared first. */
    val shares: StateFlow<List<Share>> = useCases.getSharedLinks().asState(scope, emptyList())

    /**
     * The songs shared as links of their own, by [LibraryFiles.identityKey], for the lists that mark them: looked up per
     * row, which a search of [shares] for each would not be. One whose copy is gone is not among them, its link opening
     * nothing.
     */
    val sharedSongKeys: StateFlow<Set<String>> = keysOf(SharedLinkKind.SONG)

    /** The setlists shared as links, as [sharedSongKeys] names the songs. */
    val sharedSetlistKeys: StateFlow<Set<String>> = keysOf(SharedLinkKind.SETLIST)

    private fun keysOf(kind: SharedLinkKind) = shares.map { shares ->
        shares.filter { it.kind == kind && it.state != ShareState.COPY_MISSING }.mapTo(mutableSetOf()) { LibraryFiles.identityKey(it.fileName) }.toSet()
    }.asState(scope, emptySet())

    /** Whether disconnecting now would leave a deleted item's link working, see [com.pandulapeter.campfire.domain.api.sharing.GetPendingShareStopsUseCase]. */
    val hasPendingStops: StateFlow<Boolean> = useCases.getPendingShareStops().asState(scope, false)

    private val _creations = MutableStateFlow<Map<ShareTarget, ShareCreation>>(emptyMap())

    /**
     * The last share asked for of each song and setlist, while it is made and after, until it is asked again or forgotten.
     * One per item rather than one in all, so that an item's Create link is not refused while another's copy is still
     * being uploaded after its screen went: two shares made at once never clobber each other in the account's list.
     */
    val creations = _creations.asStateFlow()

    init {
        // A share made here stands in for the account's list only until the list names it: from then on the list alone
        // says whether it is shared, so that a share stopped on another device goes from an open screen too.
        scope.launch {
            combine(shares, _creations) { listed, _ -> listed.mapTo(mutableSetOf()) { it.shareId } }.collect { listedIds ->
                _creations.update { map -> map.filterValues { (it.result as? CreateShareResult.Shared)?.share?.shareId !in listedIds } }
            }
        }
    }

    private val _stoppingShareIds = MutableStateFlow(emptySet<String>())

    /** The shares being stopped, which are still listed until the account's list says otherwise. */
    val stoppingShareIds = _stoppingShareIds.asStateFlow()

    /**
     * Shares [target] as a link, see [com.pandulapeter.campfire.domain.api.sharing.CreateShareLinkUseCase]; one at a time per item, a second request for the same item
     * while it runs ignored. [includesDrawings] is whether its songs keep what is drawn on them.
     */
    fun create(target: ShareTarget, title: String, includesDrawings: Boolean) {
        if (_creations.value[target]?.let { it.result == null } == true) return
        _creations.update { it + (target to ShareCreation(target = target, result = null)) }
        scope.launch {
            println("Sharing: create a ${target.kind.name.lowercase()} link" + if (includesDrawings) "" else " without drawings")
            val result = useCases.createShareLink(kind = target.kind, fileName = target.fileName, title = title, includesDrawings = includesDrawings)
            println(
                "Sharing: " + when (result) {
                    is CreateShareResult.Shared -> "shared"
                    CreateShareResult.TooLarge -> "too large"
                    CreateShareResult.Missing -> "missing"
                    is CreateShareResult.Failed -> "failed (${result.reason})"
                },
            )
            val listed = shareOf(shares.value, target)?.takeIf { it.state != ShareState.COPY_MISSING }
            if (result is CreateShareResult.Failed && !includesDrawings && listed?.includesDrawings == true) {
                // Another device had made the link, which works and is what the screen shows, with the drawings asked to be left out.
                messageSink.sendMessage(Message.ShareDrawingsFailed(result.reason, listed.link.provider))
                _creations.update { it - target }
                return@launch
            }
            // Only into an entry still there, so that one cleared meanwhile by a stop is not put back.
            _creations.update { map -> map[target]?.let { map + (target to it.copy(result = result)) } ?: map }
        }
    }

    /** Forgets how sharing [target] went, so that its screen offers to share it afresh; one still running is kept. */
    fun forgetCreation(target: ShareTarget) = _creations.update { map -> if (map[target]?.result != null) map - target else map }

    private val _changingDrawings = MutableStateFlow(emptyMap<String, Boolean>())

    /** The shares whose drawings are being included or left out, and which of the two, which their list says only once it is so. */
    val changingDrawings = _changingDrawings.asStateFlow()

    /** Includes what is drawn on the songs of [share] in its link, or leaves it out, saying so where it could not be done. */
    fun setDrawingsIncluded(share: Share, isIncluded: Boolean) {
        if (share.shareId in _changingDrawings.value || share.includesDrawings == isIncluded) return
        _changingDrawings.update { it + (share.shareId to isIncluded) }
        scope.launch {
            println("Sharing: ${if (isIncluded) "include the drawings in" else "leave the drawings out of"} a link")
            try {
                val failure = useCases.setShareDrawings(share.shareId, isIncluded)
                println("Sharing: " + if (failure == null) "drawings changed" else "drawings not changed ($failure)")
                failure?.let { messageSink.sendMessage(Message.ShareDrawingsFailed(it, share.link.provider)) }
            } finally {
                _changingDrawings.update { it - share.shareId }
            }
        }
    }

    /** Stops sharing [share], saying so where it could not be done. */
    fun stop(share: Share) {
        if (share.shareId in _stoppingShareIds.value) return
        _stoppingShareIds.update { it + share.shareId }
        // A share made here a moment ago is otherwise still answered by its creation once the list has let it go.
        _creations.update { map -> map.filterValues { (it.result as? CreateShareResult.Shared)?.share?.shareId != share.shareId } }
        scope.launch {
            println("Sharing: stop a link")
            try {
                useCases.stopSharing(share.shareId)?.let { messageSink.sendMessage(Message.StopSharingFailed(it, share.link.provider)) }
            } finally {
                _stoppingShareIds.update { it - share.shareId }
            }
        }
    }

    private val _isStoppingEverything = MutableStateFlow(false)

    /** Whether every share is being stopped, see [stopEverything]. */
    val isStoppingEverything = _isStoppingEverything.asStateFlow()

    /** What follows the running stop of everything, each caller's [stopEverything] `onStopped` in the order asked. */
    private val onEverythingStopped = mutableListOf<() -> Unit>()

    /**
     * Stops every share of the account, saying so where some could not be stopped; one request at a time, a request
     * arriving while one runs joining it rather than starting another.
     *
     * @param onStopped Called once every share is stopped, and only then: what the caller does next (a disconnect) is
     *   one the user asked for with no link left working. A request that joins a running one has its own called when that
     *   one succeeds, so a Disconnect confirmed meanwhile is not lost, and dropped where it fails, as its own would be.
     */
    fun stopEverything(onStopped: () -> Unit = {}) {
        onEverythingStopped += onStopped
        if (_isStoppingEverything.value) {
            println("Sharing: stop everything joins the one running")
            return
        }
        _isStoppingEverything.value = true
        _creations.update { map -> map.filterValues { it.result !is CreateShareResult.Shared } }
        // An account's list lives in its own service's folder, so every share in it names the same service.
        val provider = shares.value.firstOrNull()?.link?.provider
        scope.launch {
            println("Sharing: stop everything")
            var isSettled = false
            try {
                val failure = useCases.stopSharingEverything()
                // Taken in the same step as the stop ends, so that a request arriving after it starts one of its own.
                val followers = onEverythingStopped.toList().also { onEverythingStopped.clear() }
                _isStoppingEverything.value = false
                isSettled = true
                when (failure) {
                    null -> followers.forEach { it() }
                    else -> {
                        println("Sharing: stop everything failed ($failure)")
                        messageSink.sendMessage(Message.StopSharingEverythingFailed(failure, provider))
                    }
                }
            } finally {
                if (!isSettled) {
                    onEverythingStopped.clear()
                    _isStoppingEverything.value = false
                }
            }
        }
    }

    private val _refreshFailure = MutableStateFlow<SharingFailure?>(null)

    /**
     * Why the account's list could not be read when it was last asked for, null where it could. It outlives the screen, as
     * [shares] does, so that a page opened again is right from its first frame, and is forgotten with the connection.
     */
    val refreshFailure = _refreshFailure.asStateFlow()

    init {
        scope.launch { syncState.collect { if (it !is SyncState.Connected) _refreshFailure.value = null } }
    }

    /** Reads the account's list of shares again, see [com.pandulapeter.campfire.domain.api.sharing.LoadSharedLinksUseCase]. */
    suspend fun refresh() {
        _refreshFailure.value = useCases.loadSharedLinks()
    }
}

/** A request to share [target], and its [result] once it is in. */
data class ShareCreation(
    val target: ShareTarget,
    val result: CreateShareResult?,
)
