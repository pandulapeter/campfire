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

import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.preferences.songOverridesOf
import com.pandulapeter.campfire.data.model.preferences.withSongRenamed
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.api.SetlistRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import kotlinx.coroutines.CancellationException

/**
 * Everything in the library that refers to a song by its file name - the setlists holding it, its saved
 * transposition, tempo and capo and the sections folded in it - moved to [newFileName], or dropped where that is null. The walk a rename and a deletion both make
 * once the new file has been written or the file is gone, which is why it is shared: neither is undone at that point,
 * so every reference is attempted even after one fails, and whether all of them followed is the answer rather than an
 * exception. The caller runs it [kotlinx.coroutines.NonCancellable], for the same reason.
 *
 * Which setlists name the song is asked of the files ([SetlistRepository.loadSetlistFileNamesNaming]) rather than of
 * the cache, which does not know a setlist sync or an import wrote since the last rescan; not being able to ask counts
 * as a reference that did not follow.
 *
 * What each changed setlist and the preferences held is answered as the very change that dropped it found it, for a
 * deletion's Undo.
 */
internal suspend fun followSongReferences(
    setlistRepository: SetlistRepository,
    userPreferencesRepository: UserPreferencesRepository,
    logger: Logger,
    fileName: String,
    newFileName: String?,
): FollowedSongReferences {
    val setlists = mutableMapOf<String, List<Setlist.Entry>>()
    var overrides = SongOverrides()
    val failures = mutableListOf<Exception>()
    suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        failures += exception
        null
    }
    attempt { setlistRepository.loadSetlistFileNamesNaming(fileName) }.orEmpty().forEach { setlistFileName ->
        attempt {
            setlistRepository.updateSetlist(setlistFileName) { latest ->
                setlists[setlistFileName] = latest.entries
                latest.copy(
                    // An entry spelling the song in another case or Unicode form names the same file.
                    entries = if (newFileName == null) {
                        latest.entries.filterNot { LibraryFiles.isSameLibraryName(it.songFileName, fileName) }
                    } else {
                        latest.entries.map { entry -> if (LibraryFiles.isSameLibraryName(entry.songFileName, fileName)) entry.copy(songFileName = newFileName) else entry }
                    },
                )
            }
        }
    }
    attempt {
        userPreferencesRepository.updateUserPreferences {
            overrides = it.songOverridesOf(fileName)
            it.withSongRenamed(fileName, newFileName)
        }
    }
    failures.forEach { logger.log("A reference to \"$fileName\" could not be updated: ${it.message}") }
    return FollowedSongReferences(haveAllFollowed = failures.isEmpty(), setlists = setlists, overrides = overrides)
}

/** What [followSongReferences] did: [setlists] are the entries each had before, [overrides] what the preferences kept. */
internal class FollowedSongReferences(
    val haveAllFollowed: Boolean,
    val setlists: Map<String, List<Setlist.Entry>>,
    val overrides: SongOverrides,
)
