/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.SungProblems
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.grid.TuneInstrumentLines
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ABC
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_FILL
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_END
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.STYLE_START
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.HIDDEN
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.OVER
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TIME
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE
import com.pandulapeter.campfire.chordpro.syntax.GridShapes

/**
 * Finds what the backing style reader and the grid reader pass over or play otherwise than written, and what ChordPro
 * rejects in an environment's start or a `{chorus}` that Campfire reads as meant ([ChordProProblem]), each at its place
 * in the whole text, for an editor to draw over the [ChordProHighlighter]'s tokens. It is not part of
 * the highlighter, which reads a line at a time, since a problem may depend on lines far apart: a repeat left open, or
 * a style's meter against all of its tracks.
 *
 * Both readers are total and stay so; this only says where they gave in. It reads the text in one walk, linear in its
 * length, so a caller may run it per version of a text being typed (off the main thread, as it reads the whole text);
 * a text naming `{x_campfire_over}` or hiding a grid is parsed once more, for the sections whose chords match nothing
 * and the grids their names find, and so is one holding a tab, for the bars its reader cannot play ([TabProblems]). Names that find nothing, and names given twice, are problems wherever a line names a
 * grid to sing over or a style to play ([StyleReferenceProblems]).
 * Lines are read as written, so a backing line continued with a backslash over several lines is not checked.
 */
public object ChordProProblems {

    /**
     * The problems of [text], in the order of their ranges' starts. [knownStyles] are the styles a line may name that
     * the text does not define, as a `{x_campfire_style}` line stores them (the app's built-in ids): naming any other
     * is a problem. [tabPlayer] is who reads the tabs ([ChordProTabPlayback.tabsOf], for the standard tuning of an unnamed
     * staff); its tabs are not checked where it is null ([TabProblems]).
     */
    public fun of(text: String, knownStyles: Set<String> = emptySet(), tabPlayer: TabPlayer? = null): List<ChordProProblem> {
        val problems = mutableListOf<ChordProProblem>()
        val directives = mutableListOf<Triple<String, String, Int>>()
        var grids = 0
        var gridStart: IntRange? = null
        val lineStarts = ChordProLines.lineStartOffsets(text)
        val backing = BackingProblems(problems)
        var grid: GridProblems? = null
        var beats = DEFAULT_BEATS
        val sung = if (ChordProVocabulary.mayHold(text, OVER) || ChordProVocabulary.mayHold(text, HIDDEN)) ChordProSungSections.problemsOf(text) else SungProblems.NONE
        for (scanned in ChordProLineScanner.scan(text)) {
            val lineStart = lineStarts[scanned.index]
            val directive = scanned.directive
            when {
                directive?.name == TUNE && scanned.environment == ABC -> valueOf(scanned, lineStart)?.let { (value, offset) -> unknownInstrumentIn(value, offset) }?.let(problems::add)
                scanned.isSourceComment || scanned.isDelegated -> Unit
                directive != null -> {
                    if (directive.name == TIME) ChordProTime.parse(directive.value)?.let { beats = it.first }
                    val environment = ChordProEnvironments.startOfEnvironment(directive.name)
                    if (environment != null || directive.name == CHORUS) environmentStartLine(scanned, lineStart, environment, problems)
                    if (environment == GRID) {
                        grid?.end()
                        grid = GridProblems(GridShapes.marginsOf(directive.value), beats, problems)
                        gridStart = lineRangeOf(scanned, lineStart)
                    }
                    when (directive.name) {
                        STYLE_START, BACKING_TRACK, BACKING_FILL -> backingLine(scanned, lineStart, backing)
                        // A file of several songs ends a block left open where the next song begins, as the reader does.
                        STYLE_END, "new_song", "ns" -> backing.end()
                    }
                    valueOf(scanned, lineStart)?.let { (value, offset) ->
                        directives += Triple(directive.name, value, offset)
                        if (directive.name == OVER) unknownGridIn(value, offset, sung)?.let(problems::add)
                    }
                }
                scanned.environment == GRID -> {
                    grid?.line(scanned.raw, lineStart)
                    // The parser numbers a grid as it reads its first line, so one holding none is not counted.
                    gridStart?.takeIf { scanned.trimmed.isNotEmpty() }?.let { start ->
                        if (grids++ in sung.shadowedGrids) problems += ChordProProblem(ChordProProblem.Kind.SHADOWED_GRID, start)
                        gridStart = null
                    }
                }
            }
            if (scanned.index in sung.unmatchedLines) problems += ChordProProblem(ChordProProblem.Kind.SUNG_CHORDS_UNMATCHED, lineRangeOf(scanned, lineStart))
            if (scanned.environmentAfter != GRID) {
                grid?.end()
                grid = null
                gridStart = null
            }
        }
        grid?.end()
        backing.end()
        StyleReferenceProblems.addTo(problems, directives, knownStyles)
        if (tabPlayer != null && (ChordProVocabulary.mayHold(text, TAB) || ChordProVocabulary.mayHold(text, SHORT_TAB_START))) {
            TabProblems.addTo(problems, text, lineStarts, tabPlayer)
        }
        return problems.sortedBy { it.range.first }
    }

    /** The range of the whole text [scanned] stands on, without the spaces around it. */
    private fun lineRangeOf(scanned: ChordProLineScanner.ScannedLine, lineStart: Int): IntRange {
        val indent = scanned.raw.indexOfFirst { !it.isWhitespace() }
        return lineStart + indent..lineStart + indent + scanned.trimmed.length - 1
    }

    /**
     * The problem of an `{x_campfire_over}` whose [value], written at [valueOffset], names a grid [sung] does not find, at
     * the name; null where it names one, nothing, or `none`.
     */
    private fun unknownGridIn(value: String, valueOffset: Int, sung: SungProblems): ChordProProblem? {
        if (SungOverDirectives.read(value)?.takeUnless { it.isNone || sung.findsGrid(it.name) } == null) return null
        val start = valueOffset + value.indexOfFirst { !it.isWhitespace() }
        val range = BackingStyleLines.nameRangeOf(value.trim()) ?: return null
        return ChordProProblem(ChordProProblem.Kind.UNKNOWN_GRID, start + range.first..start + range.last)
    }

    /** The problem of an `{x_campfire_tune}` whose [value], written at [valueOffset], names an instrument that plays no melody, at the name. */
    private fun unknownInstrumentIn(value: String, valueOffset: Int): ChordProProblem? {
        val name = TuneInstrumentLines.nameIn(value)?.takeIf { TuneInstrumentLines.instrumentOf(it) == null } ?: return null
        val start = value.lastIndexOf(name).takeIf { it >= 0 } ?: return null
        return ChordProProblem(ChordProProblem.Kind.UNKNOWN_TUNE_INSTRUMENT, valueOffset + start until valueOffset + start + name.length)
    }

    /**
     * What ChordPro rejects in the start of [environment] (null for a `{chorus}` recall) and Campfire reads as meant: a
     * quote nothing closes, a section's or tab's words beside its label, and a grid's shape of no cells; and a grid
     * labelled with the reserved `none`.
     */
    private fun environmentStartLine(
        scanned: ChordProLineScanner.ScannedLine,
        lineStart: Int,
        environment: String?,
        problems: MutableList<ChordProProblem>,
    ) {
        val (value, valueOffset) = valueOf(scanned, lineStart) ?: return
        fun mark(kind: ChordProProblem.Kind, range: IntRange) {
            problems += ChordProProblem(kind, valueOffset + range.first..valueOffset + range.last)
        }
        ChordProKeyValues.wordsOf(value)?.forEach { word ->
            word.unclosedQuote?.let { quote -> mark(ChordProProblem.Kind.UNCLOSED_QUOTE, quote..value.trimEnd().lastIndex) }
        }
        when {
            environment == null || environment.lowercase() in ChordProEnvironments.delegateEnvironments -> Unit
            environment == GRID -> {
                GridShapes.shapeWithoutCellsIn(value)?.let { mark(ChordProProblem.Kind.GRID_SHAPE_WITHOUT_CELLS, it) }
                if (SungOverDirectives.isReserved(GridShapes.labelOf(value))) {
                    mark(ChordProProblem.Kind.RESERVED_GRID_LABEL, value.indexOfFirst { !it.isWhitespace() }..value.trimEnd().lastIndex)
                }
            }
            else -> ChordProEnvironments.strayWords(value).forEach { mark(ChordProProblem.Kind.STRAY_ATTRIBUTE, it) }
        }
    }

    /** The value of the directive on [scanned] as written and where it starts in the whole text, or null where it has none. */
    private fun valueOf(scanned: ChordProLineScanner.ScannedLine, lineStart: Int): Pair<String, Int>? {
        val line = scanned.raw
        val indent = line.indexOfFirst { !it.isWhitespace() }
        val close = line.lastIndexOf('}')
        val valueStart = ChordProDirectives.directiveValueStart(scanned.trimmed)?.plus(indent)?.takeIf { it <= close } ?: return null
        return line.substring(valueStart, close) to lineStart + valueStart
    }

    private fun backingLine(scanned: ChordProLineScanner.ScannedLine, lineStart: Int, backing: BackingProblems) {
        val written = valueOf(scanned, lineStart)
        val value = written?.first.orEmpty()
        val valueOffset = written?.second ?: lineStart
        if (scanned.directive?.name == STYLE_START) {
            backing.styleLine(value, valueOffset)
        } else {
            backing.trackLine(value, valueOffset, lineRangeOf(scanned, lineStart))
        }
    }

    private const val CHORUS = "chorus"
    private const val SHORT_TAB_START = "sot"
    private const val DEFAULT_BEATS = 4
}
