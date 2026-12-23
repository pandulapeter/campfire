/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.edit.ChordProExtras
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.repository.api.SongContentRepository
import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.data.repository.api.StyleRepository
import com.pandulapeter.campfire.domain.api.export.FindLibraryExtrasUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Factory

@Factory
internal class FindLibraryExtrasUseCaseImpl(
    private val songRepository: SongRepository,
    private val songContentRepository: SongContentRepository,
    private val styleRepository: StyleRepository,
) : FindLibraryExtrasUseCase {

    override suspend operator fun invoke(): Set<ChordProExtra> = withContext(Dispatchers.Default) {
        val found = mutableSetOf<ChordProExtra>()
        if (styleRepository.loadStyleFileSizes().isNotEmpty()) found += ChordProExtra.BACKING
        val fileNames = songRepository.loadSongFileSizes().filterValues { it <= ImportLimits.MAX_TEXT_FILE_SIZE }.keys
        for (batch in fileNames.chunked(READ_BATCH_SIZE)) {
            // Only what is still missing is looked for, so that a song holding what was found already costs next to nothing.
            songContentRepository.loadSongContents(batch).forEach { found += ChordProExtras.extrasIn(it.text, among = ChordProExtra.entries.toSet() - found) }
            if (found.size == ChordProExtra.entries.size) break
        }
        found
    }

    private companion object {

        /** The batch the library's export reads in, so that no more of the library is held at once. */
        const val READ_BATCH_SIZE = 64
    }
}
