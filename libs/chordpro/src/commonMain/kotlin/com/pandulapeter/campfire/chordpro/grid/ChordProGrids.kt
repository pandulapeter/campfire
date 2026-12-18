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

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong

/** A song's grids, each environment one grid to play, however the song is cut into sections around its lines. */
public object ChordProGrids {

    /**
     * Every grid environment of [song] holding a bar, in the order the song writes them. A grid's lines are
     * gathered across the sections a blank line, a comment, a `{transpose}`, a `{tempo}`, or a `{time}` cuts it into, so a
     * repeat spanning any of them plays as one; a chorus recalled later adds nothing, its grid being the one written.
     *
     * The chord names are [song]'s own, never transposed here: given the song the song view draws (moved by
     * `ChordProTransposer.transpose` with the song's `{transpose}` and the reader's transposition), they are the names
     * drawn, a mid-song `{transpose}` included.
     */
    public fun gridsOf(song: ChordProSong): List<PlayableGrid> =
        buildersOf(song) { true }.entries.sortedBy { it.key }.mapNotNull { (environment, builder) -> builder.build(environment) }

    /**
     * The tempo and the time signature in force where the grid environment [environment] of [song] starts, whether it
     * holds a bar or not; null where the song holds no line of it.
     */
    internal fun timingAt(song: ChordProSong, environment: Int): ChordProBlock.Timing? =
        buildersOf(song) { it == environment }[environment]?.let { ChordProBlock.Timing(tempo = it.tempo, time = it.time) }

    private fun buildersOf(song: ChordProSong, isRead: (environment: Int) -> Boolean): Map<Int, Builder> {
        val builders = linkedMapOf<Int, Builder>()
        var tempo = song.metadata.tempo
        var time = song.metadata.time
        fun read(blocks: List<ChordProBlock>) {
            blocks.forEach { block ->
                when (block) {
                    is ChordProBlock.Timing -> {
                        tempo = block.tempo
                        time = block.time
                    }
                    is ChordProBlock.Section -> block.lines.forEach { line ->
                        if (line is ChordProLine.Grid && isRead(line.environment)) builders.getOrPut(line.environment) { Builder(line.label, tempo, time) }.add(line)
                    }
                    is ChordProBlock.ChorusRecall -> read(block.blocks)
                    else -> Unit
                }
            }
        }
        read(song.blocks)
        return builders
    }

    /** One grid environment's lines as they are found, each line once. */
    private class Builder(val label: String?, val tempo: String?, val time: String?) {
        private val lines = linkedMapOf<Int, ChordProLine.Grid>()

        fun add(line: ChordProLine.Grid) {
            if (line.line !in lines) lines[line.line] = line
        }

        fun build(environment: Int): PlayableGrid? {
            val ordered = lines.values.sortedBy { it.line }
            // The playback numbers a bar's line by its place in the list it is handed, and the identity is the line's own.
            val tokens = ordered.map { it.tokens }
            val bars = ChordProGridPlayback.barsOf(tokens).map { it.copy(line = ordered[it.line].line) }
            if (bars.isEmpty()) return null
            val written = ChordProGridBars.linesOf(tokens)
            val passes = GridSectionPasses.passesOf(written)
            // A pass is only cut off where every pass was heard whole, which the cap on a grid's heard bars may prevent.
            val pass = if (passes != null && passes > 1 && bars.size % passes == 0) bars.subList(0, bars.size / passes) else bars
            return PlayableGrid(
                environment = environment,
                label = label,
                lines = ordered,
                tempo = tempo,
                time = time,
                bars = bars,
                isHidden = ordered.first().isHidden,
                pass = pass,
                folds = GridFolds.foldsOf(written, bars),
            )
        }
    }
}
