/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryCollections
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import org.koin.core.annotation.Factory

/** How many links [withSharedLinkImport] keeps a record of, the most recently imported ones. */
internal const val MAX_SHARED_LINK_IMPORTS = 100

/**
 * How many names [withSharedLinkImport] keeps for one link, the most recently written ones: a setlist link can hold any
 * number of songs, and `preferences.json` is written again on every change of a preference.
 */
internal const val MAX_SHARED_LINK_IMPORT_PATHS = 1_000

/**
 * Records on this device which library files an import of a shared link wrote under the names it asked for, so that a
 * later import of the same link starts them on Replace, see `GetSharedLinkImportUseCase`. Run by `ApplyImportUseCase`.
 */
@Factory
internal class RememberSharedLinkImportUseCaseImpl(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val logger: Logger,
) {

    /**
     * Adds these names to what [linkKey]'s link is remembered for, never forgetting any recorded before: a file the
     * link brought back unchanged is not written again, and is still the link's. Only the names the link asked for
     * belong here, never a numbered copy kept beside one of the library's. Never throws: a record that could not be
     * written costs only the next update's preselection.
     *
     * @param linkKey The link's `SharedLink.Readable.importKey`: its file id, the one part of a link another link cannot
     *   borrow, since it decides which bytes the link serves (bare for Dropbox, as versions before Google Drive kept it,
     *   `gdrive:<id>` for Google Drive).
     */
    suspend operator fun invoke(linkKey: String, songFileNames: Collection<String>, setlistFileNames: Collection<String>) {
        val paths = songFileNames.map { "${LibraryCollections.SONGS.id}/$it" } + setlistFileNames.map { "${LibraryCollections.SETLISTS.id}/$it" }
        if (linkKey.isBlank() || paths.isEmpty()) return
        logger.recovering(
            describe = { "Could not remember a shared link's import: ${it.message}" },
            fallback = {},
        ) {
            userPreferencesRepository.updateUserPreferences { it.copy(sharedLinkImports = it.sharedLinkImports.withSharedLinkImport(linkKey, paths)) }
        }
    }
}

/**
 * The record with [paths] added to [linkKey]'s entry, which moves to the end as the most recent. A union and never a
 * replacement, since an import does not write what the library already holds unchanged, and a path written again under
 * another spelling of its name keeps only the newer one. Past the limits the oldest links and paths are dropped, which
 * costs only a Replace preselected for them.
 */
internal fun Map<String, List<String>>.withSharedLinkImport(linkKey: String, paths: Collection<String>): Map<String, List<String>> {
    val merged = (this[linkKey].orEmpty() + paths)
        .asReversed()
        .distinctBy { path -> path.substringBefore('/') + '/' + LibraryFiles.identityKey(path.substringAfter('/')) }
        .asReversed()
        .takeLast(MAX_SHARED_LINK_IMPORT_PATHS)
    return ((this - linkKey) + (linkKey to merged)).toList().takeLast(MAX_SHARED_LINK_IMPORTS).toMap()
}
