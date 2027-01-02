/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.layout.size
import com.pandulapeter.campfire.data.model.setlist.Setlist

/**
 * Where each page of a setlist's pager sits in the setlist, see [SongPagerControls], with what the setlist says there.
 *
 * @param noteByPage The note on each page's place, empty for none.
 * @param breaksByPage The breaks between each page's song and that of the page before it, those of the entries with no page included.
 * @param closingBreaks The breaks after the last page's song, found in the same way.
 */
internal data class SetlistSlots(
    val slotByPage: List<Int>,
    val entryCount: Int,
    val noteByPage: List<String>,
    val breaksByPage: List<List<Setlist.Break>>,
    val closingBreaks: List<Setlist.Break> = emptyList(),
)

/** A missing page invalidates the numbering, while absent entries still count toward the total. */
internal fun buildSetlistSlots(entries: List<Setlist.Entry>, closingBreaks: List<Setlist.Break>, songFileNames: List<String>): SetlistSlots? {
    val entryIndexByFileName = mutableMapOf<String, Int>()
    entries.forEachIndexed { index, entry ->
        if (entry.songFileName !in entryIndexByFileName) entryIndexByFileName[entry.songFileName] = index
    }
    val slotByPage = songFileNames.map { entryIndexByFileName[it] ?: return null }
    return SetlistSlots(
        slotByPage = slotByPage,
        entryCount = entries.size,
        noteByPage = slotByPage.map { entries[it].note },
        breaksByPage = slotByPage.mapIndexed { page, slot ->
            val previous = if (page == 0) -1 else slotByPage[page - 1]
            if (previous < slot) entries.subList(previous + 1, slot + 1).flatMap { it.breaks } else emptyList()
        },
        closingBreaks = entries.drop((slotByPage.lastOrNull() ?: -1) + 1).flatMap { it.breaks } + closingBreaks,
    )
}
