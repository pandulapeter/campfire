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

import com.pandulapeter.campfire.chordpro.edit.libraryFilesNamedBy
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.repository.api.ImageRepository
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.SharedLinksRepository
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.domain.api.songs.DeleteSongUseCase
import com.pandulapeter.campfire.domain.api.songs.DeletedSong
import com.pandulapeter.campfire.domain.api.songs.SongDeletion
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class DeleteSongUseCaseImpl(
    private val songRepository: SongRepository,
    private val songContentRepository: SongContentRepository,
    private val imageRepository: ImageRepository,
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
     * The text is read, and what it names held, before the file goes: afterwards nothing says what Undo brings back.
     */
    override suspend operator fun invoke(fileName: String): SongDeletion {
        val text = songContentRepository.loadSongContent(fileName, useCache = false)?.text
        if (text != null) imageRepository.keepForUndo(libraryFilesNamedBy(text))
        songRepository.deleteSong(fileName)
        return withContext(NonCancellable) {
            sharedLinksRepository.stopSharingDeleted(SharedLinkKind.SONG, fileName)
            val references = followSongReferences(setlistRepository, userPreferencesRepository, logger, fileName = fileName, newFileName = null)
            SongDeletion(
                haveReferencesBeenRemoved = references.haveAllFollowed,
                deleted = text?.let { DeletedSong(fileName = fileName, text = it, setlists = references.setlists, overrides = references.overrides) },
            )
        }
    }
}
