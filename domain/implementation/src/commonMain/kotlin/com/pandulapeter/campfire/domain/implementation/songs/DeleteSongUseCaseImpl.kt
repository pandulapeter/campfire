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
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.repository.api.RecentlyDeletedRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.songs.DeleteSongUseCase
import com.pandulapeter.campfire.domain.api.songs.SongDeletion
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
     * are cleaned up too, so that nothing refers to a file that is no longer there. Once the file is gone that walk is
     * not cancellable, so a screen going away half way through cannot leave the rest of it undone, and it is the
     * rename's walk (`followSongReferences`), so one reference that cannot be removed does not stop the others.
     *
     * A song shared as a link stops being shared: only here is the deletion known as one, since sync sees a rename the
     * same way.
     *
     * What brings the song back is kept twice under one record: before the file goes, so that a process killed at any
     * moment leaves the song in the library, among the recently deleted ones, or in both; and once the walk has said what
     * it removed, which is also the try with the room the deletion made on a full device.
     */
    override suspend operator fun invoke(fileName: String): SongDeletion {
        var kept: RecentlyDeleted.Song? = null
        try {
            songRepository.deleteSong(fileName) { text ->
                kept = recentlyDeletedRepository.addSong(DeletedSong(fileName = fileName, text = text, setlists = emptyMap(), overrides = SongOverrides()))
            }
        } catch (exception: Exception) {
            kept?.let { recentlyDeletedRepository.withdraw(it.id) }
            throw exception
        }
        return withContext(NonCancellable) {
            sharedLinksRepository.stopSharingDeleted(SharedLinkKind.SONG, fileName)
            val references = followSongReferences(setlistRepository, userPreferencesRepository, logger, fileName = fileName, newFileName = null)
            SongDeletion(
                haveReferencesBeenRemoved = references.haveAllFollowed,
                deleted = kept?.let {
                    recentlyDeletedRepository.keepAgain(it.copy(song = it.song.copy(setlists = references.setlists, overrides = references.overrides)))
                },
            )
        }
    }
}
