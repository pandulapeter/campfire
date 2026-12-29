/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.songs

import com.pandulapeter.campfire.data.model.song.EditorDraft

interface DeleteSongUseCase {

    /**
     * Deletes the file and removes the song from every setlist and from everything the preferences keep for it
     * ([com.pandulapeter.campfire.data.model.preferences.UserPreferences.withSongRenamed]). Throws when the file
     * could not be deleted, and nothing else has been touched then. Once it is gone the rest is attempted whatever
     * fails, and what was deleted is kept on the device for `RecentlyDeletedRepository.KEPT_DAYS`, unless `RecentlyDeleted.isKept`
     * says that it could not be. [RestoreSongUseCase] undoes it.
     *
     * @param unsavedTexts Asked for what was typed in the song and never saved, kept with it for [RestoreSongUseCase] to hand back:
     *   right before the file goes, as an import may have kept the deletion waiting while more was typed.
     */
    suspend operator fun invoke(fileName: String, unsavedTexts: () -> List<EditorDraft> = { emptyList() }): SongDeletion
}
