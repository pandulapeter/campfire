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

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretChords
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretTracks
import com.pandulapeter.campfire.chordpro.edit.ChordProGridRows
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.ChordSuggestions
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSectionLabels
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading

/**
 * What the caret stands in, which the quick buttons' second row offers the parts or values of: **a line's buttons name its
 * parts; with the caret inside a part, the row lists that part's values** ([editorCaretContextOf]). Each kind but
 * [Content] is named by a label at the row's start, and the row changes with an animation only when the kind does.
 */
internal sealed interface EditorCaretContext {

    /** Anywhere else: chords, formatting, and sections. */
    data object Content : EditorCaretContext

    /** A grid's row of [kind]: what its rows are made of. */
    data class GridRow(val kind: ChordProGridRows.Kind) : EditorCaretContext

    /**
     * The name of a style ([com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.valueWritten]): the song's own
     * [styles] by name, then the built-ins of [meter] (beats and unit; the song's where null). [scope] is whose style
     * line it is, which can be taken out for what it falls back to (a grid's to the song's style, a sung part's to its
     * grid's); the song's own, which nothing stands in for, offers none.
     */
    data class StyleName(
        val styles: List<String>,
        val meter: Pair<Int, Int>?,
        val scope: ChordProCaretSections.StyleScope?,
    ) : EditorCaretContext

    /** The grid a sung-over line names: the [names] the song's grids are found by, never the reserved one. */
    data class GridName(val names: List<String>) : EditorCaretContext

    /** How many passes of its grid a sung-over line plays. */
    data object Times : EditorCaretContext

    /** A `{time}`'s meter, or a style's. */
    data object Meter : EditorCaretContext

    /** A chord in brackets on a lyric line: the chords it most likely wants ([suggestions], in the field's notation). */
    data class Chord(val suggestions: List<String>) : EditorCaretContext

    /**
     * A track line: its steps (a drum's where [instrument] is one), Bar line, Add track, and Fill where it is no fill
     * ([isFill]) of an instrument Campfire plays.
     */
    data class TrackLine(val instrument: BackingInstrument?, val isFill: Boolean) : EditorCaretContext

    /** A style line: its name, time signature, and swing, and Add track. */
    data object StyleLine : EditorCaretContext

    /** A grid's start line: its name, style, passes ([passes], null where its repeats are written in its bars), and hiding. */
    data class GridStart(val isHidden: Boolean, val passes: Int?) : EditorCaretContext

    /** A sung-over line: its grid, style, and passes. */
    data object SungOverLine : EditorCaretContext
}

/**
 * What [caret] stands in within [text] (the field's, written in [notation]), most specific first: a value of a backing
 * directive, a chord, a backing directive's line, a grid's row, else [EditorCaretContext.Content]. The backing's
 * contexts are offered only where [isBackingShown] (the Backing tracks switch), since a switch only hides; a `{time}`'s
 * meter, a chord, and a grid's rows are the song's own. A chord nothing is suggested for leaves the content
 * row, as does a heading in brackets (`[Verse 1]`), which a chord picked would replace.
 */
internal fun editorCaretContextOf(text: String, caret: Int, isBackingShown: Boolean, notation: ChordNotation): EditorCaretContext {
    val directive = ChordProCaretDirectives.at(text, caret)
    if (directive != null) {
        val part = directive.partAt(caret)
        if (directive.kind == Kind.TIME && part != null) return EditorCaretContext.Meter
        if (isBackingShown) backingContextOf(text, caret, directive, part?.name, isInPart = part != null)?.let { return it }
    }
    ChordProCaretChords.at(text, caret)?.takeIf { ChordSheetSectionLabels.headingOf("[${text.substring(it.start, it.end)}]", startsParagraph = true) == null }?.let { chord ->
        val suggestions = chordSuggestionsOf(text, chord, notation)
        if (suggestions.isNotEmpty()) return EditorCaretContext.Chord(suggestions)
    }
    return ChordProGridRows.kindAt(text, caret)?.let(EditorCaretContext::GridRow) ?: EditorCaretContext.Content
}

private fun backingContextOf(text: String, caret: Int, directive: ChordProCaretDirectives.Directive, part: String?, isInPart: Boolean): EditorCaretContext? = when (directive.kind) {
        Kind.STYLE -> EditorCaretContext.StyleName(
            styles = ChordProBacking.stylesIn(text).map { it.name }.distinct(),
            meter = ChordProCaretSections.meterAt(text, caret),
            scope = ChordProCaretSections.styleScopeOf(text, directive.line),
        )
        Kind.GRID_START -> {
            val grid = ChordProCaretSections.gridAt(text, caret)
            EditorCaretContext.GridStart(isHidden = grid?.isHidden == true, passes = grid?.passes)
        }
        Kind.SUNG_OVER -> when {
            !isInPart -> EditorCaretContext.SungOverLine
            part == TIMES_ATTRIBUTE -> EditorCaretContext.Times
            part == null || part == LABEL_ATTRIBUTE -> EditorCaretContext.GridName(
                ChordProSungSections.gridNamesOf(text).entries.sortedBy { it.key }.map { it.value }.filterNot(ChordProSungSections::isReservedName).distinct(),
            )
            else -> EditorCaretContext.SungOverLine
        }
        Kind.STYLE_START -> if (isInPart && part == TIME_ATTRIBUTE) EditorCaretContext.Meter else EditorCaretContext.StyleLine
        Kind.TRACK, Kind.FILL -> ChordProCaretTracks.trackAt(text, caret).let { track ->
            EditorCaretContext.TrackLine(instrument = track?.track?.kind, isFill = track?.track?.isFill != false)
        }
        Kind.TIME -> null
    }

/**
 * The chords the Visual pane's chord sheet offers for [chord] (`ChordSuggestions.atLyricPlace`), read of [text] in the
 * standard notation, as the pane reads its draft, and given back in the field's [notation].
 */
private fun chordSuggestionsOf(text: String, chord: ChordProCaretChords.ChordAtCaret, notation: ChordNotation): List<String> {
    val standard = if (notation == ChordNotation.STANDARD) text else ChordProNotation.convertText(text, notation, ChordNotation.STANDARD)
    val blocks = ChordProSongBlocks.blocksOf(standard)
    val lyrics = blocks.firstNotNullOfOrNull { block -> block.lines.firstOrNull { it.line == chord.line }?.lyrics } ?: return emptyList()
    val named = lyrics.chords.indices.filter { ChordProLyricChords.bracketOf(lyrics, it) != null }
    val position = chord.bracket?.let { named.getOrNull(it) }?.let { lyrics.chords[it].position } ?: emptyBracketPlaceOf(text, chord, lyrics.text.length)
    val suggestions = ChordSuggestions.atLyricPlace(blocks, ChordProGridSections.sectionsOf(standard), BackingDraftReading(standard).key, chord.line, position, chord.bracket)
    return suggestions.map { ChordProNotation.shownName(it, notation) }
}

/**
 * Where an empty bracket stands among its line's words: the letters before it, brackets and tags left out, as the parser
 * leaves them out of the line's text. Character references are counted as written, which only moves the place the
 * suggestions are weighed from by a few letters.
 */
private fun emptyBracketPlaceOf(text: String, chord: ChordProCaretChords.ChordAtCaret, length: Int): Int {
    val lineStart = text.lastIndexOf('\n', (chord.start - 1).coerceAtLeast(0)).let { if (it < 0 || it >= chord.start) 0 else it + 1 }
    var count = 0
    var depth: Char? = null
    for (character in text.substring(lineStart, (chord.start - 1).coerceAtLeast(lineStart))) {
        when {
            depth == null && (character == '[' || character == '<') -> depth = if (character == '[') ']' else '>'
            depth != null && character == depth -> depth = null
            depth == null -> count++
        }
    }
    return count.coerceAtMost(length)
}

private const val TIMES_ATTRIBUTE = "times"
private const val LABEL_ATTRIBUTE = "label"
private const val TIME_ATTRIBUTE = "time"
