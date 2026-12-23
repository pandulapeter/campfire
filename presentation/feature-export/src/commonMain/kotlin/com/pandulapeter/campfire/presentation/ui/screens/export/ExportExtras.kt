/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.chordpro.edit.ChordProExtras
import com.pandulapeter.campfire.domain.api.export.IsExportedWithPicturesUseCase
import com.pandulapeter.campfire.presentation.ui.print.PrintSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * This source with what its songs' files can be exported without ([PrintSource.extras]) and, for a lone song, which of it
 * makes the song a zip ([PrintSource.filedExtras]): each kind naming a file of the library with the other left out, so that
 * the song is a zip until both are.
 */
internal suspend fun PrintSource.withExtras(isExportedWithPictures: IsExportedWithPicturesUseCase): PrintSource {
    val texts = songs.mapNotNull { it.text }
    val extras = withContext(Dispatchers.Default) {
        texts.fold(emptySet<ChordProExtra>()) { found, text -> found + ChordProExtras.extrasIn(text, among = ChordProExtra.entries.toSet() - found) }
    }
    val text = texts.singleOrNull()?.takeUnless { hasSeveralSongs }
    return copy(
        extras = extras,
        filedExtras = if (text == null) {
            emptySet()
        } else {
            FILED_EXTRAS.filterTo(mutableSetOf()) { it in extras && isExportedWithPictures(ChordProExtras.without(text, FILED_EXTRAS - it)) }
        },
    )
}

/** What names files of the library, which go into its zip with the song. */
private val FILED_EXTRAS = setOf(ChordProExtra.IMAGES, ChordProExtra.ATTACHMENTS)
