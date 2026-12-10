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

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingStyleLines
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLayout
import com.pandulapeter.campfire.chordpro.backing.BackingTrackLines
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The editor's Shortcuts' writes into a groove's track lines where they are written: a step typed over or between the
 * steps, a track added, and a fill. A new line is written as the groovebox writes one ([BackingTrackLines.write]), its
 * steps in the column of the line it goes under; every other line, and everything after a track's `;`, is kept.
 */
public object ChordProCaretTracks {

    /** The track the line at a caret writes, and whether a fill of it is written in its groove. */
    public data class TrackAtCaret(val track: BackingTrack, val hasFill: Boolean)

    /** The track the line at [caret] writes, or null where it writes none. */
    public fun trackAt(text: String, caret: Int): TrackAtCaret? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        val track = trackOf(directive) ?: return null
        val block = blocksOf(text).firstOrNull { block -> block.tracks.any { it.index == directive.line } }
        return TrackAtCaret(track, block?.tracks?.any { it.track.fills(track) } == true)
    }

    /**
     * [text] with the step [token] written at the selection [start] to [end] of a track line's steps: a collapsed caret at
     * the start of a step or inside one types over it, the caret then at the start of the next step (bar lines skipped) or
     * past the last; anywhere else (between steps, past the last, a selection), and a bar line ([BAR_LINE]) anywhere, it is
     * inserted as a word of its own, the caret after it. A caret before the steps writes at their start, one past them (the track's `;` and attributes) at
     * their end, which is never passed. Null where the selection stands on no track line.
     */
    public fun stepWritten(text: String, start: Int, end: Int, token: String): Written? {
        val directive = ChordProCaretDirectives.at(text, start)?.takeIf { it.kind == Kind.TRACK || it.kind == Kind.FILL } ?: return null
        val steps = directive.part(null) ?: return null
        val from = start.coerceIn(steps.start, steps.end)
        val to = end.coerceIn(from, steps.end)
        val layout = BackingTrackLayout.of(directive.value)
        if (from == to && layout != null && token != BAR_LINE) {
            val valueStart = steps.start - stepsStartOf(directive.value, layout)
            val tokens = layout.bars.flatten().map { (valueStart + it.range.first)..(valueStart + it.range.last) }
            val index = tokens.indexOfFirst { from in it }
            if (index >= 0) {
                val replaced = tokens[index]
                val edited = text.replaceRange(replaced.first, replaced.last + 1, token)
                val shift = token.length - (replaced.last + 1 - replaced.first)
                val next = tokens.getOrNull(index + 1)?.first?.plus(shift) ?: (replaced.first + token.length)
                return Written(edited, next)
            }
        }
        val before = text.getOrNull(from - 1)
        val after = text.getOrNull(to)
        val opening = if (before == null || before.isWhitespace()) "" else " "
        val closing = if (after == null || after.isWhitespace() || after == '}' || after == ';' || to == steps.end) "" else " "
        val written = opening + token + closing
        return Written(text.replaceRange(from, to, written), from + opening.length + token.length)
    }

    /** Where the steps of a track [value] start among its characters, as [ChordProCaretDirectives] reads them. */
    private fun stepsStartOf(value: String, layout: BackingTrackLayout): Int {
        val stepsEnd = layout.attributes ?: value.length
        return (layout.headerEnd + 1 until stepsEnd).firstOrNull { !value[it].isWhitespace() } ?: stepsEnd
    }

    /**
     * [text] with a track of [instrument] (an instrument's id) under the track line at [caret], rests in as many bars and
     * steps as that track has, or after the last track line of the groove whose line is at [caret], rests in its
     * resolution ([BackingStyle.resolution]) and as many bars as its longest track; the caret on the new track's first
     * step. Null where [caret] stands on no track or groove line.
     */
    public fun trackAdded(text: String, caret: Int, instrument: String): Written? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        return when (directive.kind) {
            Kind.TRACK, Kind.FILL -> {
                val track = trackOf(directive) ?: return null
                val bars = (track.pattern as? BackingPattern.Steps)?.bars?.takeIf { it.isNotEmpty() }?.map { it.size } ?: listOf(DEFAULT_STEPS)
                lineAdded(text, directive.line, directive.line + 1, newTrack(instrument, bars))
            }
            Kind.GROOVE_START -> blocksOf(text).firstOrNull { it.grooveLine == directive.line }?.let { trackAdded(text, it, instrument) }
            else -> null
        }
    }

    /**
     * Where the start line of the groove whose block the line at [caret] stands in ends (its start line, its track lines,
     * its end line, and what stands between them), else the text's first groove's; null where the text writes no groove. Where the Backing menu's
     * Add track puts the caret, for the groove line's own Add track to pick the instrument.
     */
    public fun grooveLineFor(text: String, caret: Int): Int? {
        val blocks = blocksOf(text)
        val line = lineOf(text, caret.coerceIn(0, text.length))
        val block = blocks.lastOrNull { line >= it.grooveLine && line <= it.lastLine } ?: blocks.firstOrNull() ?: return null
        return ChordProLineOffsets.lineEndOf(text, ChordProLineOffsets.lineStartOf(text, block.grooveLine))
    }

    private fun trackAdded(text: String, block: Block, instrument: String): Written {
        val tracks = block.tracks.map { it.track }
        val header = BackingStyleLines.read(block.grooveValue)
        val style = BackingStyle(name = header.name, tracks = tracks, beats = header.beats, unit = header.unit)
        val barCount = tracks.maxOfOrNull { (it.pattern as? BackingPattern.Steps)?.bars?.size ?: 0 }?.coerceAtLeast(1) ?: 1
        val column = block.tracks.lastOrNull()?.index ?: block.grooveLine
        return lineAdded(text, column, block.tracksEnd, newTrack(instrument, List(barCount) { style.resolution() }))
    }

    /**
     * [text] with the caret on the first step of the fill of the track at [caret] where its groove writes one, else with
     * one added right under the track: one bar of rests as long as the track's first. Null where [caret] stands on no
     * track line, or on a fill.
     */
    public fun fillOf(text: String, caret: Int): Written? {
        val directive = ChordProCaretDirectives.at(text, caret)?.takeIf { it.kind == Kind.TRACK } ?: return null
        val track = trackOf(directive) ?: return null
        val fill = blocksOf(text).firstOrNull { block -> block.tracks.any { it.index == directive.line } }?.tracks?.firstOrNull { it.track.fills(track) }
        if (fill != null) {
            val lineStart = ChordProLineOffsets.lineStartOf(text, fill.index)
            val steps = ChordProCaretDirectives.onLine(text, lineStart)?.part(null)
            return Written(text, steps?.start ?: lineStart)
        }
        val steps = (track.pattern as? BackingPattern.Steps)?.bars?.firstOrNull()?.size ?: DEFAULT_STEPS
        return lineAdded(text, directive.line, directive.line + 1, BackingTrack.fillOf(track, BackingPattern.Steps(listOf(List(steps) { BackingStep.Rest }))))
    }

    /** The track or fill the line of [directive] writes, or null where it is neither or writes none. */
    private fun trackOf(directive: ChordProCaretDirectives.Directive) = when (directive.kind) {
        Kind.TRACK -> BackingTrackLines.read(directive.value, isFill = false)
        Kind.FILL -> BackingTrackLines.read(directive.value, isFill = true)
        else -> null
    }

    private fun newTrack(instrument: String, bars: List<Int>) =
        BackingTrack(name = null, instrument = instrument, pattern = BackingPattern.Steps(bars.map { size -> List(size) { BackingStep.Rest } }))

    /** [text] with [track] written as a line before the written line [at], its steps in the column of the line [columnOf]. */
    private fun lineAdded(text: String, columnOf: Int, at: Int, track: BackingTrack): Written {
        val column = BackingTrackLines.stepsColumn(lineAt(text, columnOf)) ?: 0
        val line = BackingTrackLines.write(track, column)
        val offset = ChordProLineOffsets.lineStartOf(text, at)
        val separator = ChordProLines.lineSeparatorOf(text)
        val isAppended = offset >= text.length && text.isNotEmpty() && !ChordProLines.endsWithLineBreak(text)
        val written = if (isAppended) "$separator$line" else "$line$separator"
        val lineStart = if (isAppended) offset + separator.length else offset
        val edited = text.replaceRange(offset, offset, written)
        val steps = ChordProCaretDirectives.onLine(edited, lineStart)?.part(null)
        return Written(edited, steps?.start ?: lineStart)
    }

    private fun lineAt(text: String, line: Int): String {
        val start = ChordProLineOffsets.lineStartOf(text, line)
        return text.substring(start, ChordProLineOffsets.lineEndOf(text, start))
    }

    /** The written line [offset] stands on: the number of line breaks that end before it. */
    private fun lineOf(text: String, offset: Int): Int {
        var line = 0
        var end = ChordProLineOffsets.lineEndOf(text, 0)
        while (end < text.length) {
            val next = end + ChordProLineOffsets.lineBreakLengthAt(text, end)
            if (next > offset) break
            line++
            end = ChordProLineOffsets.lineEndOf(text, next)
        }
        return line
    }

    /**
     * A groove's start line and the track and fill lines after it, up to its end line (its [lastLine]), else the next start
     * line, as `ChordProBacking` gathers them; [tracksEnd] is the written line after its last track line, else after its
     * start line, where a new track goes.
     */
    private class Block(val grooveLine: Int, val grooveValue: String?) {
        val tracks = mutableListOf<IndexedTrack>()
        var lastLine = grooveLine
        var tracksEnd = grooveLine + 1
        var isOpen = true
    }

    private class IndexedTrack(val index: Int, val track: BackingTrack)

    private fun blocksOf(text: String): List<Block> {
        val blocks = mutableListOf<Block>()
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.directive?.takeUnless { line.isSourceComment } ?: return@forEach
            val open = blocks.lastOrNull()?.takeIf { it.isOpen }
            when {
                // A file of several songs ends a block left open where the next song begins, as the reader does.
                !line.isDelegated && (directive.name == "new_song" || directive.name == "ns") -> open?.isOpen = false
                directive.name == ChordProVocabulary.GROOVE_START -> {
                    open?.isOpen = false
                    blocks += Block(line.index, directive.value)
                }
                directive.name == ChordProVocabulary.GROOVE_END -> open?.let { block ->
                    block.lastLine = line.index + line.writtenLines.size - 1
                    block.isOpen = false
                }
                // One outside every block belongs to none.
                BackingTrackLines.isTrackLine(directive.name) -> open?.let { block ->
                    BackingTrackLines.read(directive)?.let { block.tracks += IndexedTrack(line.index, it) }
                    block.lastLine = line.index + line.writtenLines.size - 1
                    block.tracksEnd = block.lastLine + 1
                }
            }
        }
        return blocks
    }

    /** The token between two bars of a track's steps. */
    public const val BAR_LINE: String = "|"

    /** The steps of a bar of a track added where nothing says how many: eighths of 4/4. */
    private const val DEFAULT_STEPS = 8
}
