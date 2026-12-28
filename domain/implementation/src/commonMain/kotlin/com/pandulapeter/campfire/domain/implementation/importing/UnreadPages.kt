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

import com.pandulapeter.campfire.chordpro.convert.ChordSheet

/**
 * What of the document [fileName] could not be read while the rest of it was, named for the report by its pages as an
 * address names a PDF's (`songbook.pdf#page=3-5,9`), which needs no word in any language; null where every page was read.
 */
internal fun ChordSheet.unreadPagesOf(fileName: String): String? {
    val runs = mutableListOf<IntRange>()
    for (number in pages.indices.filter { pages[it].isUnread }.map { it + 1 }) {
        val last = runs.lastOrNull()
        if (last?.last == number - 1) runs[runs.lastIndex] = last.first..number else runs += number..number
    }
    if (runs.isEmpty()) return null
    return "$fileName#page=" + runs.joinToString(",") { if (it.first == it.last) "${it.first}" else "${it.first}-${it.last}" }
}
