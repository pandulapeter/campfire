/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.preferences.songOverridesOf
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.songs.DeleteSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SongDeletion
import com.pandulapeter.campfire.domain.implementation.deletion.withdrawFailed
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class DeleteSongUseCaseImpl(
    private val songRepository: SongRepository,
    private val recentlyDeletedRepository: RecentlyDeletedRepository,
    private val setlistRepository: SetlistRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val sharedLinksRepository: SharedLinksRepository,
    private val logger: Logger,
) : DeleteSongUseCase {

    /**
     * A deleted song must not stay behind as a dangling entry: every setlist that held it and its saved transposition
     * are cleaned up too, so that nothing refers to a file that is no longer there. The walk is the
     * rename's (`followSongReferences`), so one reference that cannot be removed does not stop the others.
     *
     * None of it is cancellable, nor the wait for an import to let go of the library: a screen going away right after the
     * file went would have the repository answer with a cancellation, which reads as a deletion that failed, and would leave
     * the rest of the walk undone.
     *
     * A song shared as a link stops being shared: only here is the deletion known as one, since sync sees a rename the
     * same way.
     *
     * What brings the song back, its place in every setlist and its settings included, is read and kept before anything
     * is written, so that a process killed at any moment leaves the library whole, or a record a restore makes it whole
     * with. A full device is tried again once the deletion has made room.
     */
    override suspend operator fun invoke(fileName: String, unsavedTexts: () -> List<EditorDraft>): SongDeletion = withContext(NonCancellable) {
        val setlists = attempt { setlistRepository.loadSetlistsNaming(fileName) }.orEmpty().map { DeletedSong.Place(setlistFileName = it.fileName, entries = it.entries) }
        val overrides = attempt { userPreferencesRepository.loadUserPreferencesIfNeeded() }?.songOverridesOf(fileName) ?: SongOverrides()
        var kept: RecentlyDeleted.Song? = null
        try {
            songRepository.deleteSong(fileName) { text ->
                kept = recentlyDeletedRepository.addSong(DeletedSong(fileName = fileName, text = text, setlists = setlists, overrides = overrides, unsavedTexts = unsavedTexts()))
            }
        } catch (exception: Exception) {
            recentlyDeletedRepository.withdrawFailed(kept, fileName) { songRepository.loadSongFileSizes().keys }
            throw exception
        }
        sharedLinksRepository.stopSharingDeleted(SharedLinkKind.SONG, fileName)
        val haveReferencesBeenRemoved = followSongReferences(setlistRepository, userPreferencesRepository, logger, fileName = fileName, newFileName = null)
        SongDeletion(
            haveReferencesBeenRemoved = haveReferencesBeenRemoved,
            deleted = kept?.let { recentlyDeletedRepository.keepAgain(it) },
        )
    }

    /** What cannot be read stops no deletion: the song comes back without it. */
    private suspend fun <T> attempt(read: suspend () -> T): T? =
        logger.recovering(describe = { "Could not read what refers to a song about to be deleted: ${it::class.simpleName}" }, fallback = { null }) { read() }
}
