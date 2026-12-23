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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.GridEnvironmentSpan
import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProAttachmentDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Finds what a song's file says besides the song ([ChordProExtra]) and takes it out of its text, every other byte kept.
 *
 * A line is judged as the song reads it: inside a tab, a tune, or a text block, only what is a directive there. A line
 * written for one instrument's players (`{image-guitar: …}`) goes with the others, and so does a `#` line naming a picture
 * or an attachment, since the library keeps, and an archive carries, the file it names.
 */
public object ChordProExtras {

    /** Which of [among] the song of [text] holds: those [without] would take anything out for. */
    public fun extrasIn(text: String, among: Set<ChordProExtra> = ChordProExtra.entries.toSet()): Set<ChordProExtra> {
        val possible = among.filterTo(mutableSetOf()) { mayHold(text, it) }
        val found = mutableSetOf<ChordProExtra>()
        if (possible.isEmpty()) return found
        for (line in ChordProLineScanner.read(text)) {
            extraOn(line)?.takeIf { it in possible }?.let(found::add)
            if (found.size == possible.size) break
        }
        return found
    }

    /**
     * [text] without any of [extras], the blank lines around what is gone not left doubled; the text itself where it holds
     * none of them.
     */
    public fun without(text: String, extras: Set<ChordProExtra>): String {
        val possible = extras.filterTo(mutableSetOf()) { mayHold(text, it) }
        if (possible.isEmpty()) return text
        val scanned = ChordProLineScanner.read(text).toList()
        val lines = ChordProLines.splitLines(text)
        val isRemoved = BooleanArray(lines.size)
        fun remove(line: ChordProLineScanner.ScannedLine) = isRemoved.fill(true, line.index, line.index + line.writtenLines.size)
        scanned.forEach { line -> if (extraOn(line) in possible) remove(line) }
        if (ChordProExtra.BACKING in possible) {
            if (ChordProBacking.mayDefineStyles(text)) ChordProBacking.blockLinesIn(text).forEach(::remove)
            if (ChordProVocabulary.mayHold(text, ChordProVocabulary.HIDDEN)) removeHiddenGrids(scanned, lines, isRemoved, ::remove)
        }
        if (isRemoved.none { it }) return text
        removeDoubledBlanks(lines, isRemoved)
        return withoutLines(text, isRemoved)
    }

    private fun mayHold(text: String, extra: ChordProExtra) = namesOf(extra).any { ChordProVocabulary.mayHold(text, it) }

    /** What the name of every directive of [extra] starts with. */
    private fun namesOf(extra: ChordProExtra) = when (extra) {
        ChordProExtra.TAGS -> listOf(ChordProMetaItems.TAG_NAME, ChordProVocabulary.META)
        ChordProExtra.IMAGES -> listOf(ChordProImageDirectives.IMAGE, ChordProVocabulary.META)
        ChordProExtra.ATTACHMENTS -> listOf(ChordProVocabulary.META)
        ChordProExtra.DRAWINGS -> listOf(ChordProVocabulary.MARK)
        ChordProExtra.BACKING -> listOf(ChordProVocabulary.CAMPFIRE_PREFIX)
    }

    private fun extraOn(line: ChordProLineScanner.ScannedLine): ChordProExtra? {
        if (line.isSourceComment) {
            return when {
                ChordProImageDirectives.keptSourcesOn(line.raw).isNotEmpty() -> ChordProExtra.IMAGES
                ChordProAttachmentDirectives.sourceOn(line.raw) != null -> ChordProExtra.ATTACHMENTS
                else -> null
            }
        }
        val written = line.directive ?: return null
        val directive = if (ChordProDirectives.hasSelectorSuffix(written.name)) written.copy(name = written.name.substringBeforeLast('-')) else written
        return when {
            directive.name.startsWith(ChordProVocabulary.MARK) -> ChordProExtra.DRAWINGS
            directive.name.startsWith(ChordProVocabulary.CAMPFIRE_PREFIX) -> ChordProExtra.BACKING
            directive.name == ChordProMetaItems.TAG_NAME || ChordProMetaItems.isTagMeta(directive) -> ChordProExtra.TAGS
            directive.name == ChordProImageDirectives.IMAGE || ChordProMetaItems.isCoverMeta(directive) -> ChordProExtra.IMAGES
            ChordProMetaItems.isAttachmentMeta(directive) -> ChordProExtra.ATTACHMENTS
            else -> null
        }
    }

    /**
     * Takes out the grids hidden from the page, which every other program would print and this one would show without the
     * line hiding them, with the strokes drawn on them while they were shown. A standard directive among their lines says
     * something of the song and stays, as does another environment's end closing one.
     */
    private fun removeHiddenGrids(
        scanned: List<ChordProLineScanner.ScannedLine>,
        lines: List<String>,
        isRemoved: BooleanArray,
        remove: (ChordProLineScanner.ScannedLine) -> Unit,
    ) = GridEnvironmentSpan.spansOf(scanned).filter(GridSectionHiding::isHidden).forEach { span ->
        // One left open reaches to the next environment, and what stands after its last bars is not its own.
        val last = if (span.isClosed) span.end else span.lines.last().index
        var place = scanned.binarySearchBy(span.start) { it.index }
        while (place < scanned.size && scanned[place].index <= last) {
            val line = scanned[place++]
            val name = line.directive?.name
            if (name == null || line.index == span.start || ChordProEnvironments.endOfEnvironment(name) == ChordProVocabulary.GRID) remove(line)
        }
        for (index in span.drawnFrom(lines) until span.start) {
            if (LyricMarkLines.markOf(lines[index])?.anchor != LyricMark.Anchor.CHARACTER) isRemoved[index] = true
        }
    }

    /**
     * Of the blank lines that come to stand together where lines between them are gone, leaves as many as the most that
     * stood together there, and none that would open or end the text where it did not open or end with them.
     */
    private fun removeDoubledBlanks(lines: List<String>, isRemoved: BooleanArray) {
        var index = 0
        while (index < lines.size) {
            val start = index
            val blanks = mutableListOf<IntRange>()
            var hasRemoved = false
            while (index < lines.size && (isRemoved[index] || lines[index].isBlank())) {
                if (isRemoved[index]) {
                    hasRemoved = true
                    index++
                } else {
                    val from = index
                    while (index < lines.size && !isRemoved[index] && lines[index].isBlank()) index++
                    blanks += from until index
                }
            }
            if (hasRemoved) {
                val kept = when {
                    start == 0 -> blanks.firstOrNull { it.first == 0 }
                    index == lines.size -> blanks.lastOrNull { it.last == lines.lastIndex }
                    else -> blanks.maxByOrNull { it.last - it.first }
                }
                blanks.forEach { if (it != kept) isRemoved.fill(true, it.first, it.last + 1) }
            }
            if (index == start) index++
        }
    }

    /** [text] without its lines [isRemoved] names, cut out of it rather than joined anew, so that a file mixing its line breaks keeps each. */
    private fun withoutLines(text: String, isRemoved: BooleanArray): String {
        val starts = ChordProLines.lineStartOffsets(text)
        val kept = StringBuilder(text.length)
        starts.forEachIndexed { line, start ->
            if (!isRemoved[line]) kept.append(text, start, if (line < starts.lastIndex) starts[line + 1] else text.length)
        }
        // The line now last ended in a break that led to the one gone after it.
        if (isRemoved.last() && !ChordProLines.endsWithLineBreak(text) && kept.isNotEmpty()) {
            kept.setLength(kept.length - if (kept.endsWith("\r\n")) 2 else 1)
        }
        return kept.toString()
    }
}
