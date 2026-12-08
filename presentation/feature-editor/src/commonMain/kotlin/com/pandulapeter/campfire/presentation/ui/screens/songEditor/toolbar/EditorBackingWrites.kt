/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.toolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sungSectionLabelOf

/**
 * [text] with a grid of the chords of the section the caret at [offset] stands in, a bar for each and a row for each
 * line, written after the section and named as the song names it ([names], the kinds' names in the reader's language);
 * null where the caret stands in no section with a chord.
 */
internal fun chartFromChordsOf(text: String, offset: Int, names: Map<SectionKind, String>): String? {
    val at = ChordProChartFromChords.sectionAt(text, offset) ?: return null
    val section = ChordProChartFromChords.sectionOf(sungSectionLabelOf(at.section, names), ChordProChartFromChords.chordsOf(at.section, barsPerChord = 1))
    return ChordProGridSections.withChartInserted(text, at.line, listOf(section))
}

/**
 * Chart from chords for the section at the caret ([chartFromChordsOf]), one undo step, the caret after the grid; nothing
 * where the caret stands in no section with a chord.
 */
internal fun TextFieldState.insertChartFromChords(names: Map<SectionKind, String>) {
    val before = text.toString()
    val written = chartFromChordsOf(before, selection.max, names)
    if (written == null) {
        println("Editor: chart from chords found no chords at the caret")
        return
    }
    writeChange(before, written)
    println("Editor: chart from chords added")
}

/**
 * Backing style: [style], a built-in's text to start from, written into a song playing none
 * ([BackingDraftText.withStyle]: its name after the header's directives, its tracks after it), one undo step; in a song
 * naming one already, the caret is put on that line instead, as a button for a directive the file holds selects it.
 */
internal fun TextFieldState.insertBackingStyle(style: BackingStyle?) {
    val before = text.toString()
    if (ChordProBacking.styleNameOf(ChordProParser.parseMetadata(before)) != null) {
        val line = before.indexOf(BACKING_DIRECTIVE, ignoreCase = true)
        if (line >= 0) edit { selection = TextRange(line) }
        println("Editor: backing style already named")
        return
    }
    if (style == null) {
        println("Editor: no backing style of the song's meter")
        return
    }
    writeChange(before, BackingDraftText.withStyle(before, style))
    println("Editor: backing style added")
}

/** Writes [after] in place of [before], the field's text, as the one span between their shared ends, the caret after it. */
private fun TextFieldState.writeChange(before: String, after: String) {
    var start = 0
    while (start < before.length && start < after.length && before[start] == after[start]) start++
    var beforeEnd = before.length
    var afterEnd = after.length
    while (beforeEnd > start && afterEnd > start && before[beforeEnd - 1] == after[afterEnd - 1]) {
        beforeEnd--
        afterEnd--
    }
    edit {
        replace(start, beforeEnd, after.substring(start, afterEnd))
        selection = TextRange(afterEnd)
    }
}

private const val BACKING_DIRECTIVE = "x_campfire_backing"
