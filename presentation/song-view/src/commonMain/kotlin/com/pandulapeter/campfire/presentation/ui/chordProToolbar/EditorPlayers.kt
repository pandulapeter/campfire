/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.tabs.instrumentOfSelector
import com.pandulapeter.campfire.presentation.ui.tabs.tabInstruments

/**
 * This insertion as the editor writes it for the players [selector] names (an instrument's id, null for any instrument,
 * which changes nothing): a tab for that instrument with its empty staff where tabs are written for it
 * ([tabInstruments]), for any instrument where they are not; and a section, a grid, a tune, or a comment with the
 * selector on its start line where that line can take one (`{start_of_verse-ukulele}`, never `{start_of_solo}`).
 * What goes into the header, markup, and everything else stays as it is: a key change or a colour is no part written
 * for some players.
 */
internal fun EditorInsertion.writtenFor(selector: String?): EditorInsertion {
    if (selector == null || metadataName != null || formatting != null) return this
    tabStaff?.let { staffFor ->
        val instrument = instrumentOfSelector(selector)?.takeIf { it in tabInstruments } ?: return this
        return EditorInsertion.tab(label, selector = instrument.id, staff = staffFor(instrument))
    }
    if (!isSongSection && !wrapsEachLine && !prefix.startsWith(SECTION_START)) return this
    return copy(prefix = prefix.withSelector(suffix, selector), emptyPrefix = emptyPrefix.withSelector(emptySuffix, selector))
}

/**
 * This opening half of an insertion with [selector] on the directive its first line starts, read whole with [closing]
 * where the opening ends on that line (`{comment: ` and `}`); unchanged where that directive takes none.
 */
private fun String.withSelector(closing: String, selector: String): String {
    val lineEnd = indexOf('\n')
    val firstLine = if (lineEnd < 0) this else substring(0, lineEnd)
    val directive = if (lineEnd < 0) firstLine + closing.substringBefore('\n') else firstLine
    val written = ChordProConditionals.withSelector(directive, selector)
    // A selector is written inside the directive's name, which stands within the first line's own characters.
    return written.dropLast(directive.length - firstLine.length) + substring(firstLine.length)
}

private const val SECTION_START = "{start_of_"
