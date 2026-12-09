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
 * the `{tempo}` and `{time}` lines standing directly before it, which go with it, and every other block plays on in the
 * tempo and time signature it played in, a line of its own written before one that would otherwise change. A line holds
 * from where it stands, so what is in force at a block is the last one written before it, else the song's.
 */
internal object ChordProBlockTimings {

    /**
     * [after], a block edit of [before], with every block of it that [origins] names (by its index in [before]'s blocks,
     * null for none to keep) in the tempo and time signature it played in there. A block that comes to open the song
     * brings its own lines into the header as the song's, and sets the header's where it played in another.
     */
    fun withTimingsKept(before: String, after: String, origins: List<Int?>): String {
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

    /** [text] with a `{tempo}` or `{time}` line of [value] directly before [block], replacing its own one. */
    private fun withOwnLine(text: String, block: SongBlock, field: Field, value: String): String {
        val lines = ChordProLines.splitLines(text).toMutableList()
        val line = "{${field.directiveName}: $value}"
        val existing = (block.leadLine until block.firstLine).firstOrNull { ChordProSectionTimings.kindOf(lines[it]) == field }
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
