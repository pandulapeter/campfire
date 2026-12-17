/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.song.SongLanguage
import com.pandulapeter.campfire.data.model.song.Tag
import com.pandulapeter.campfire.domain.api.library.ScreenData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull

/**
 * Which of the two values standing for none ([Tag.NONE], [SongLanguage.UNKNOWN]) the library still has songs for. One
 * it has none for leaves what the user selected, unlike a real tag, which is kept for the song that brings it back:
 * any song imported without a tag would bring back "No tags", narrowing the list to itself long after the last song
 * was tagged.
 */
internal data class OfferedNone(
    private val isTagOffered: Boolean,
    private val isLanguageOffered: Boolean,
) {

    fun tagsKeptOf(selected: Set<String>) = if (isTagOffered) selected else selected - Tag.NONE

    fun languagesKeptOf(selected: Set<String>) = if (isLanguageOffered) selected else selected - SongLanguage.UNKNOWN
}

/** The [OfferedNone] of every library read whole; one still being read may not have reached the songs without a tag. */
internal fun Flow<DataState<ScreenData>>.offeredNone(): Flow<OfferedNone> = this
    .mapNotNull { state -> (state as? DataState.Idle)?.data?.takeIf { it.isWholeLibrary } }
    .map { library ->
        OfferedNone(
            isTagOffered = library.libraryTags.any { it.isNone },
            isLanguageOffered = library.libraryLanguages.any { it.isNone },
        )
    }
