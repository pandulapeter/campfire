/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.domain.api.importing.PageCropper
import com.pandulapeter.campfire.domain.api.importing.PageSongLines
import com.pandulapeter.campfire.pageSong.PageLine
import com.pandulapeter.campfire.pageSong.PageLineScores

/**
 * A [PageCropper] answering [songLinesOf] for every page and [documentScoresOf] for every document, recording the pages
 * and documents it was asked about.
 */
internal class FakePageCropper(
    private val documentScoresOf: (lines: List<PageLine>) -> List<PageLineScores>? = { null },
    private val songLinesOf: (lines: List<String>) -> PageSongLines? = { null },
) : PageCropper {

    val asked = mutableListOf<List<String>>()
    val askedLines = mutableListOf<List<PageLine>>()
    val askedDocuments = mutableListOf<List<PageLine>>()

    override suspend fun songLinesOf(lines: List<PageLine>): PageSongLines? {
        val texts = lines.map { it.text }
        asked += texts
        askedLines += lines
        return songLinesOf.invoke(texts)
    }

    override suspend fun documentScoresOf(lines: List<PageLine>): List<PageLineScores>? {
        askedDocuments += lines
        return documentScoresOf.invoke(lines)
    }
}

/**
 * A crop keeping [kept], with [headerLines] heading the song, with [isCut] leaving out lines past the model's cap, and
 * certain that [clutterLines] are clutter, giving each line its chance in [clutterChances], and taking [detailLines] for the details.
 */
internal fun songLines(
    vararg kept: Int,
    titleLine: Int? = null,
    artistLine: Int? = null,
    headerLines: List<Int> = emptyList(),
    isCut: Boolean = false,
    clutterLines: Set<Int> = emptySet(),
    clutterChances: List<Float> = emptyList(),
    detailLines: Set<Int> = emptySet(),
) = PageSongLines(
    keptLines = kept.toList(),
    titleLine = titleLine,
    artistLine = artistLine,
    headerLines = headerLines,
    isCut = isCut,
    clutterLines = clutterLines,
    clutterChances = clutterChances,
    detailLines = detailLines,
)
