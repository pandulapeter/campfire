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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretTracks
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sungSectionLabelOf
import com.pandulapeter.campfire.presentation.ui.workbench.chartBeatsPerBarOf

/**
 * [text] with a grid of the chords of the section the caret at [offset] stands in, each line starting a bar, each chord as
 * long as the one default makes it (`ChordProChartFromChords.sectionOf`, in the song's meter), written after the section
 * and named as the song names it ([names], the kinds' names in the reader's language); null where the caret stands in no
 * section with a chord.
 */
internal fun chartFromChordsOf(text: String, offset: Int, names: Map<SectionKind, String>): String? {
    val at = ChordProChartFromChords.sectionAt(text, offset) ?: return null
    val section = ChordProChartFromChords.sectionOf(
        label = sungSectionLabelOf(at.section, names),
        lines = at.section.lines,
        beatsPerBar = chartBeatsPerBarOf(BackingDraftReading(text).timeSignature),
    )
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
 * New style: [text] with a copy of [builtIn] (the first built-in of the song's meter) as a style of its own, under a name
 * no style of it has (`Folk`, else `Folk 2`, …), so that it is always a new block, never an edit of one the song holds:
 * where the song names no style, named by its own `{x_campfire_style}` too ([BackingDraftText.withStyle]), else written
 * beside the others for a style name to pick. The caret ends its style line.
 */
internal fun newStyleWritten(text: String, builtIn: BackingStyle): ChordProCaretWrites.Written {
    val taken = ChordProBacking.stylesIn(text).map { it.name }.toSet()
    val base = builtIn.normalized().name
    val name = generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base $it" }.first { it !in taken }
    val style = builtIn.copy(name = name).normalized()
    val written = if (ChordProBacking.styleNameOf(ChordProParser.parse(text)) == null) {
        BackingDraftText.withStyle(text, style)
    } else {
        ChordProBacking.withStyle(text, style)
    }
    return ChordProCaretWrites.Written(written, styleLineEndOf(written, name) ?: ChangedStretch.of(text, written).afterEnd)
}

/** Where the line of the style named [name] ends in [text], or null where none is named so. */
private fun styleLineEndOf(text: String, name: String): Int? {
    var lineStart = 0
    while (lineStart <= text.length) {
        val directive = ChordProCaretDirectives.onLine(text, lineStart)
        val lineEnd = text.indexOf('\n', lineStart).takeIf { it >= 0 } ?: text.length
        if (directive?.kind == ChordProCaretDirectives.Kind.STYLE_START) {
            val part = directive.part(LABEL) ?: directive.part(null)
            if (part != null && text.substring(part.start, part.end).trim() == name) return lineEnd
        }
        if (lineEnd >= text.length) return null
        lineStart = lineEnd + 1
    }
    return null
}

/** New style ([newStyleWritten]) of [builtIn], one undo step; nothing where no built-in of the song's meter reads. */
internal fun TextFieldState.insertNewStyle(builtIn: BackingStyle?) {
    if (builtIn == null) {
        println("Editor: no built-in style of the song's meter")
        return
    }
    writeChanged(newStyleWritten(text.toString(), builtIn))
    println("Editor: new style added")
}

/** Style: the song's own `{x_campfire_style}` value selected, or the line added with the caret in it ([ChordProCaretSections.songStyleNamed]). */
internal fun TextFieldState.selectSongStyle() {
    writeChanged(ChordProCaretSections.songStyleNamed(text.toString()))
    println("Editor: song's style selected")
}

/**
 * Add track: the caret put at the end of the line of the style the caret stands in, else the song's first
 * ([ChordProCaretTracks.styleLineFor]), where the second row's Add track picks the instrument; false where the song has no
 * style, which the caller answers with New style.
 */
internal fun TextFieldState.moveToStyleForTrack(): Boolean {
    val end = ChordProCaretTracks.styleLineFor(text.toString(), selection.max) ?: return false
    edit { selection = TextRange(end) }
    println("Editor: style line found for a track")
    return true
}

/** Sung over (true where written): the lyric section at the caret's `{x_campfire_over}` name selected, or one started ([ChordProCaretSections.sungOverStarted]). */
internal fun TextFieldState.startSungOver(): Boolean {
    val written = ChordProCaretSections.sungOverStarted(text.toString(), selection.max)
    if (written == null) {
        println("Editor: sung over found no lyric section at the caret")
        return false
    }
    writeChanged(written)
    println("Editor: sung over started")
    return true
}

/**
 * Section's style (true where written): the style line of the grid or lyric section the caret stands in selected, or one
 * added with the caret in it ([ChordProCaretSections.styleNamed]); nothing outside both.
 */
internal fun TextFieldState.selectSectionStyle(): Boolean {
    val written = ChordProCaretSections.styleNamed(text.toString(), selection.max)
    if (written == null) {
        println("Editor: section's style found no grid or lyric section at the caret")
        return false
    }
    writeChanged(written)
    println("Editor: section's style selected")
    return true
}

/** Not shown in the song: the grid the caret stands in hidden, or shown again, the caret kept; nothing outside a grid. */
internal fun TextFieldState.toggleGridHidden() {
    val grid = ChordProCaretSections.gridAt(text.toString(), selection.max)
    val written = grid?.let { ChordProCaretWrites.hiddenSet(text.toString(), it.startOffset, isHidden = !it.isHidden) }
    if (grid == null || written == null) {
        println("Editor: grid hiding found no grid at the caret")
        return
    }
    writeKeepingSelection(written.text)
    println(if (grid.isHidden) "Editor: grid shown" else "Editor: grid hidden")
}

/** Writes [after] in place of [before], the field's text, as the stretch that changed, the caret after it. */
private fun TextFieldState.writeChange(before: String, after: String) = writeChanged(after, TextRange(ChangedStretch.of(before, after).afterEnd))

private const val LABEL = "label"
