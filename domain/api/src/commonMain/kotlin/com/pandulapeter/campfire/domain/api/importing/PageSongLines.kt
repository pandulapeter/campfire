/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.importing

import com.pandulapeter.campfire.pageSong.PageCrop
import com.pandulapeter.campfire.pageSong.PageLineLabel

/**
 * Where a page's song is among its lines, as [PageCropper.songLinesOf] found it. Every index is a position in the lines
 * it was asked about.
 *
 * @param keptLines the song and its details, in ascending order, including every line the model is not sure is clutter;
 * the title and artist lines only where the model also gives them a chance of being the song. Never a blank line: the
 * caller keeps the blank lines between kept ones.
 * @param titleLine the line the model reads as the song's title, if any.
 * @param artistLine the line the model reads as the song's artist, if any.
 * @param headerLines those of [titleLine] and [artistLine] that head the song (`PageCrop.headerLines`), which the import
 * reads as its title and artist and leaves out of it; the others stay in the song, since they may be lines of it.
 * @param isCut `PageCrop.isCut`: lines past the model's cap were left out unread.
 * @param clutterLines the lines the model is certain are clutter (`PageLineScores.isCertainlyClutter`).
 * @param detailLines the lines before the song's first and after its last that the model takes for one of its details (its key, a
 * credit, its album) and gives next to no chance of being sung, which the import reads as one or leaves out.
 * @param clutterChances the model's chance of each line it read being clutter, by the line's position.
 */
data class PageSongLines(
    val keptLines: List<Int>,
    val titleLine: Int?,
    val artistLine: Int?,
    val headerLines: List<Int>,
    val isCut: Boolean = false,
    val clutterLines: Set<Int> = emptySet(),
    val clutterChances: List<Float> = emptyList(),
    val detailLines: Set<Int> = emptySet(),
) {
    companion object {

        /** Where [crop] finds the song; null where it sees none. */
        fun of(crop: PageCrop): PageSongLines? = if (!crop.holdsSong) null else PageSongLines(
            keptLines = crop.keptLines,
            titleLine = crop.titleLine,
            artistLine = crop.artistLine,
            headerLines = crop.headerLines,
            isCut = crop.isCut,
            clutterLines = crop.scores.indices.filterTo(mutableSetOf()) { crop.scores[it].isCertainlyClutter },
            clutterChances = crop.scores.map { it[PageLineLabel.JUNK] },
            detailLines = detailLinesOf(crop),
        )

        private fun detailLinesOf(crop: PageCrop): Set<Int> {
            val sung = crop.keptLines.filter { crop.scores[it].label == PageLineLabel.SONG }
            if (sung.isEmpty()) return emptySet()
            return crop.keptLines.filterTo(mutableSetOf()) { line ->
                val scores = crop.scores[line]
                (line < sung.first() || line > sung.last()) && scores.label == PageLineLabel.METADATA && !scores.isUnsure(PageLineLabel.SONG)
            }
        }
    }
}
