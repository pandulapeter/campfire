/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings.Field
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings.InForce
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The tempo and the time signature of a song's blocks ([SongBlock]: its sections and recalls, lyric or not) kept through
 * an edit moving, copying, or removing whole blocks, as [ChordProSectionTimings] keeps a chart's grids: a block's own are
 * the `{tempo}` and `{time}` lines of its lead ([SongBlock.leadLine]), which go with it, and every other block plays on in
 * the tempo and time signature it played in, a line of its own written before one that would otherwise change. A line holds
 * from where it stands, so what is in force at a block is the last one written before it, else the song's. A lyric
 * part's own are read and set here as a grid's are by [ChordProSectionTimings] ([timingOf], [withTempo], [withTime]).
 */
public object ChordProBlockTimings {

    /** The tempo and time signature the block [block] of [text] plays in, as [ChordProSectionTimings.timingsOf] reads a grid's. */
    public fun timingOf(text: String, block: Int): GridSectionTiming? = timingsOf(text).getOrNull(block)

    /** The tempo and time signature every block of [text] plays in, by its index, read in one pass ([timingOf]'s each). */
    public fun timingsOf(text: String): List<GridSectionTiming> {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val lines = ChordProLines.splitLines(text)
        val bodyStart = ChordProHeaderLayout.bodyStartIndex(lines)
        val inForce = inForceOf(text, blocks)
        return blocks.mapIndexed { index, target ->
            val isOpening = bodyStart >= target.firstLine
            val own = if (isOpening) emptyList() else ownLinesOf(lines, target).map { ChordProSectionTimings.kindOf(lines[it]) }
            GridSectionTiming(inForce[index].tempo, inForce[index].time, Field.TEMPO in own, Field.TIME in own, isOpening)
        }
    }

    /**
     * [text] with the block [block] played at [tempo], every other block as it was, as [ChordProSectionTimings.withTempo]
     * sets a grid's: a line of its own before it, or the song's where it opens the body; a null one takes its line away.
     */
    public fun withTempo(text: String, block: Int, tempo: String?, songTempo: String): String =
        withValue(text, block, Field.TEMPO, tempo?.trim()?.takeIf { ChordProTempo.parse(it) != null }, songTempo)

    /** [text] with the block [block] played in [time], as [withTempo] sets a tempo. */
    public fun withTime(text: String, block: Int, time: String?, songTime: String): String =
        withValue(text, block, Field.TIME, time?.trim()?.takeIf { ChordProTime.parse(it) != null }, songTime)

    private fun withValue(text: String, block: Int, field: Field, value: String?, songValue: String): String {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val target = blocks.getOrNull(block) ?: return text
        val lines = ChordProLines.splitLines(text)
        val others = List(blocks.size) { it.takeUnless { it == block } }
        if (ChordProHeaderLayout.bodyStartIndex(lines) >= target.firstLine) {
            if (value == null || field.isSame(inForceOf(text, blocks)[block].of(field), value)) return text
            return withTimingsKept(text, ChordProSectionTimings.withHeaderValue(text, field, value), others)
        }
        // A song naming no value of [field] is given [songValue] first, which the blocks after this one then play on in.
        val before = if (value == null) text else ChordProSectionTimings.withSongValue(text, field, songValue)
        val written = ChordProLines.splitLines(before)
        val existing = ownLinesOf(written, ChordProSongBlocks.blocksOf(before)[block]).lastOrNull { ChordProSectionTimings.kindOf(written[it]) == field }
        val without = if (existing == null) before else ChordProLines.joinLines(written.filterIndexed { index, _ -> index != existing }, before)
        val edited = when {
            value == null || field.isSame(inForceOf(without).getOrNull(block)?.of(field), value) -> without
            existing != null -> withOwnLine(before, ChordProSongBlocks.blocksOf(before)[block], field, value)
            else -> withOwnLine(without, ChordProSongBlocks.blocksOf(without)[block], field, value)
        }
        if (edited == text) return text
        val kept = withTimingsKept(before, edited, others)
        return if (value == null && existing != null) withRestoringLineDropped(kept, block + 1, field) else kept
    }

    /**
     * [text] without the own line of [field] of the block [block] where it plays that value without it: the line a set
     * wrote so that the block kept its value, which a clear leaves repeating what is in force.
     */
    private fun withRestoringLineDropped(text: String, block: Int, field: Field): String {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block) ?: return text
        val lines = ChordProLines.splitLines(text)
        val own = ownLinesOf(lines, target).lastOrNull { ChordProSectionTimings.kindOf(lines[it]) == field } ?: return text
        val value = ChordProSectionTimings.valueOf(lines[own]) ?: return text
        val without = ChordProLines.joinLines(lines.filterIndexed { index, _ -> index != own }, text)
        return if (field.isSame(inForceOf(without).getOrNull(block)?.of(field), value)) without else text
    }

    /** The `{tempo}` and `{time}` lines of [block]'s lead (what stands between it and the block before), which move with it. */
    private fun ownLinesOf(lines: List<String>, block: SongBlock): List<Int> =
        (block.leadLine until block.firstLine).filter { ChordProSectionTimings.kindOf(lines[it]) != null }

    /**
     * [after], a block edit of [before], with every block of it that [origins] names (by its index in [before]'s blocks,
     * null for none to keep) in the tempo and time signature it played in there. A block that comes to open the song
     * brings its own lines into the header as the song's, and sets the header's where it played in another.
     */
    internal fun withTimingsKept(before: String, after: String, origins: List<Int?>): String {
        val wanted = inForceOf(before)
        var text = ChordProSectionTimings.withOpeningLinesInHeader(after) { ChordProSongBlocks.blocksOf(it).firstOrNull()?.firstLine }
        // Read again only after a line is written, so that a long song's blocks are not parsed again for each of them.
        var blocks = ChordProSongBlocks.blocksOf(text)
        var bodyStart = ChordProHeaderLayout.bodyStartIndex(ChordProLines.splitLines(text))
        var inForce = inForceOf(text, blocks)
        blocks.indices.forEach { index ->
            val want = origins.getOrNull(index)?.let(wanted::getOrNull) ?: return@forEach
            Field.entries.forEach { field ->
                val value = want.of(field) ?: return@forEach
                val block = blocks[index]
                if (field.isSame(inForce.getOrNull(index)?.of(field), value)) return@forEach
                // The block opening the body has no line of its own: a line before it is the header's, so the song's value is set.
                text = if (bodyStart >= block.firstLine) ChordProSectionTimings.withHeaderValue(text, field, value) else withOwnLine(text, block, field, value)
                blocks = ChordProSongBlocks.blocksOf(text)
                bodyStart = ChordProHeaderLayout.bodyStartIndex(ChordProLines.splitLines(text))
                inForce = inForceOf(text, blocks)
            }
        }
        return text
    }

    /** [text] with a `{tempo}` or `{time}` line of [value] as [block]'s own: its own one rewritten where it stands, else a line directly before it. */
    private fun withOwnLine(text: String, block: SongBlock, field: Field, value: String): String {
        val lines = ChordProLines.splitLines(text).toMutableList()
        val line = "{${field.directiveName}: $value}"
        val existing = ownLinesOf(lines, block).lastOrNull { ChordProSectionTimings.kindOf(lines[it]) == field }
        if (existing == null) lines.add(block.firstLine, line) else lines[existing] = line
        return ChordProLines.joinLines(lines, text)
    }

    /** The tempo and time signature in force where each block of [text] starts, by its index, its own lines included, as the parser reads them. */
    private fun inForceOf(text: String, blocks: List<SongBlock> = ChordProSongBlocks.blocksOf(text)): List<InForce> {
        val metadata = ChordProParser.parse(text).metadata
        val lines = ChordProLines.splitLines(text)
        val bodyStart = ChordProHeaderLayout.bodyStartIndex(lines)
        var tempo = metadata.tempo
        var time = metadata.time
        var read = bodyStart
        return blocks.map { block ->
            while (read < block.firstLine && read < lines.size) {
                when (ChordProSectionTimings.kindOf(lines[read])) {
                    // A value the parser cannot read changes nothing, so it is never carried before a moved block.
                    Field.TEMPO -> ChordProSectionTimings.valueOf(lines[read])?.takeIf { ChordProTempo.parse(it) != null }?.let { tempo = it }
                    Field.TIME -> ChordProSectionTimings.valueOf(lines[read])?.takeIf { ChordProTime.parse(it) != null }?.let { time = it }
                    null -> Unit
                }
                read++
            }
            InForce(tempo, time)
        }
    }
}
