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

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.ImportedFile
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.messages.Message
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportRequest
import com.pandulapeter.campfire.presentation.ui.state.importing.ImportSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

/**
 * The links the user follows: when they are checked for a new version, when one may be put in place, and what a followed
 * item's menu does. Nothing changes under a reader: a link some song details screen of the back stack shows a song of is
 * held as it is (`FollowedRepository.setOpen`) until that screen has slid away, still drawn while it does.
 *
 * @param links The followed links by their keys (`LibraryState.followedLinks`).
 * @param setlists Every setlist, the followed ones among them (`LibraryState.knownSetlists`).
 * @param openSetlistFileName The setlist open on the setlists screen (`SetlistsController.openSetlistFileName`), asked for
 *   once the links are watched, since its holder is built after this one.
 * @param enqueueImport Hands a saved copy to the import, see [saveCopy].
 */
class FollowedLinksController(
    private val scope: CoroutineScope,
    private val useCases: FollowedLinksUseCases,
    private val links: StateFlow<Map<String, FollowedLink>>,
    private val setlists: StateFlow<List<Setlist>>,
    private val backStack: List<CampfireDestination>,
    private val openSetlistFileName: () -> Flow<String?>,
    private val messageSink: MessageSink,
    private val enqueueImport: (ImportRequest) -> Unit,
) {

    private var openKeys: Set<String> = backStack.followedKeys()

    init {
        // Before the library's first read gets to the followed links, which waits for the preferences: a restored back
        // stack may show a song whose link has a new version waiting.
        setOpen(openKeys)
    }

    /** A screen opened holds its link at once; one closed goes on holding it until [onTransitionEnded]. */
    fun onBackStackChanged() = setOpen(openKeys + backStack.followedKeys())

    /** The screens that were popped are gone, and with them what held their links. */
    fun onTransitionEnded() = setOpen(backStack.followedKeys())

    private fun setOpen(keys: Set<String>) {
        openKeys = keys
        scope.launch { useCases.setOpen(keys) }
    }

    /** Asks after every followed link, as the app comes to the front; the repository asks none twice within a minute. */
    fun check() = scope.launch { useCases.check() }

    /** Asks after the links of what is on screen as it is opened, and every [WATCH_INTERVAL] while it stays there. */
    suspend fun watchShownLinks() = combine(snapshotFlow { backStack.lastOrNull() }, openSetlistFileName(), ::shownKeys).distinctUntilChanged().collectLatest { keys ->
        while (keys.isNotEmpty()) {
            useCases.check(keys)
            delay(WATCH_INTERVAL)
        }
    }

    /** Downloads what sync brought from the user's other devices, a link of theirs arriving without its content. */
    suspend fun watchArrivingLinks() {
        var known: Set<String>? = null
        links.collect { links ->
            val arrived = known?.let { links.keys - it }.orEmpty()
            known = links.keys
            if (arrived.isNotEmpty()) useCases.check(arrived)
        }
    }

    private fun shownKeys(top: CampfireDestination?, openSetlistFileName: String?) = when (top) {
        is CampfireDestination.SongDetails -> listOf(top).followedKeys()
        CampfireDestination.Setlists -> setOfNotNull(openSetlistFileName?.let(FollowedName::parse)?.key)
        else -> emptySet()
    }

    /** The link that brought [song] and nothing else, null for a song of the library or of a followed setlist. */
    fun linkOf(song: Song) = FollowedName.parse(song.fileName)?.let { links.value[it.key] }?.link?.takeIf { it.kind == SharedLinkKind.SONG }

    /** The question [song]'s Unfollow asks: about its whole setlist, by name, where a followed setlist brought it. */
    fun unfollowQuestionOf(song: Song): DialogType.Unfollow? {
        val key = FollowedName.parse(song.fileName)?.key ?: return null
        val setlist = setlists.value.firstOrNull { FollowedName.parse(it.fileName)?.key == key }
        return DialogType.Unfollow(key = key, title = setlist?.title ?: song.title, isSetlist = setlist != null)
    }

    /** Stops following the link [key], which takes its songs and setlist off this device. */
    fun unfollow(key: String) = messageSink.launch {
        println("Following: unfollow a link")
        useCases.unfollow(key)
    }

    /**
     * Imports the followed link [key] as it was last received, through the review any import of it would get, so that the
     * reader has a copy of their own to change; the link stays followed.
     */
    fun saveCopy(key: String) = scope.launch {
        val link = links.value[key]?.link ?: return@launch
        println("Following: save a copy")
        val copy = useCases.stageCopy(key)
        if (copy == null) {
            println("Following: the copy could not be read")
            messageSink.sendMessage(Message.ImportFailed)
        } else {
            val file = ImportedFile(name = "${link.shareId}.zip", bytes = ByteArray(0), staged = copy)
            enqueueImport(ImportRequest(ImportSource.SharedLink(link, file), shouldOpenSong = true, sharedLinkKey = link.importKey))
        }
    }

    private companion object {
        val WATCH_INTERVAL = 5.minutes
    }
}

/** The keys of the followed links the song details screens among these name a song or a setlist of. */
private fun List<CampfireDestination>.followedKeys() = filterIsInstance<CampfireDestination.SongDetails>()
    .flatMap { it.songFileNames + listOfNotNull(it.setlistFileName) }
    .mapNotNullTo(mutableSetOf()) { FollowedName.parse(it)?.key }
