/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.style.LibraryStyle
import com.pandulapeter.campfire.data.model.library.LibraryFileSizes
import com.pandulapeter.campfire.domain.api.library.ScreenData

/**
 * The counts the settings screen shows for the library, only once there is a library to count, and the bytes each part
 * of it takes up on disk: the song, setlist, and style files that were counted, and the pictures and attachments of
 * `library/files`.
 */
data class LibrarySummary(
    val songCount: Int,
    val setlistCount: Int,
    val styleCount: Int,
    val songsSize: Long,
    val setlistsSize: Long,
    val stylesSize: Long,
    val picturesSize: Long,
    val attachmentsSize: Long,
) {
    val size get() = songsSize + setlistsSize + stylesSize + picturesSize + attachmentsSize

    /** True for a library without a song, a setlist, or a style, whose Delete stays disabled. */
    val isEmpty get() = songCount + setlistCount + styleCount == 0
}

/**
 * The summary of [library], its listed [fileSizes], and its [styles], or null while any of them is still being read for
 * the first time. A library with an unreadable part standing in empty is not one to count, so it is null then too; styles
 * that could not be read count as none instead, since the row this is drawn as is where the songs are counted and the
 * whole library deleted, and a folder that no screen reads yet must not take that away.
 */
internal fun librarySummaryOf(
    library: DataState<ScreenData>,
    fileSizes: LibraryFileSizes?,
    styles: DataState<List<LibraryStyle>>,
): LibrarySummary? {
    val data = library.data?.takeIf { it.isWholeLibrary } ?: return null
    if (fileSizes == null) return null
    val stylesRead = styles.data ?: emptyList<LibraryStyle>().takeIf { styles is DataState.Failure } ?: return null
    return LibrarySummary(
        songCount = data.unfilteredSongs.size,
        setlistCount = data.setlists.size,
        styleCount = stylesRead.size,
        songsSize = data.unfilteredSongs.sumOf { it.size },
        setlistsSize = data.setlists.sumOf { it.size },
        stylesSize = stylesRead.sumOf { it.size },
        picturesSize = fileSizes.picturesSize,
        attachmentsSize = fileSizes.attachmentsSize,
    )
}
