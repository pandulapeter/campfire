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

/**
 * The keys a song's `{transpose}` lines put its parts in, in semitones from the key it opens in: what moves a grid, a
 * tab, or a tune sung over in another key than it is written in ([SongPlay.keyChanges]).
 *
 * @param lineKeys The key of every line of each section sung over something, every piece in order, by its ordinal.
 * @param gridKeys The key each grid opens in, as [tabKeys] and [tuneKeys] are each tab's and tune's, by its environment.
 */
internal class SungKeys private constructor(
    private val lineKeys: Map<Int, List<Int>>,
    private val gridKeys: Map<Int, Int>,
    private val tabKeys: Map<Int, Int>,
    private val tuneKeys: Map<Int, Int>,
) {

    /**
     * The [SongPlay.keyChanges] of [play], a section of [lines] sung over it: each bar is in the key of the line heard as
     * it starts ([ChordProSungBars]), since a key change may stand inside the section; the whole play is in the key the
     * section opens in where its chords do not say which line is heard when, and in [recalledIn] where it is a recalled
     * chorus, which is drawn in the one key in force at its recall.
     */
    fun changesOf(play: SongPlay, lines: List<ChordProLine>, recalledIn: Int?): List<Int> {
        val written = when (val source = play.source) {
            is PlayedGrid -> gridKeys[source.environment]
            is PlayedTab -> tabKeys[source.environment]
            is PlayedTune -> tuneKeys[source.environment]
        } ?: 0
        val keys = lineKeys[play.sung].orEmpty()
        var key = recalledIn ?: keys.firstOrNull() ?: 0
        val sungBars = if (recalledIn == null && keys.any { it != key }) ChordProSungBars.of(lines, play.bars) else null
        val changes = play.bars.indices.map { bar ->
            sungBars?.lineAt(bar)?.let { key = keys[it] }
            key - written
        }
        return if (changes.all { it == 0 }) emptyList() else changes
    }

    companion object {

        /** The keys of [song], or null where no `{transpose}` changes any after it has begun. */
        fun of(song: ChordProSong): SungKeys? {
            if (song.blocks.none { it is ChordProBlock.Transpose }) return null
            val lineKeys = mutableMapOf<Int, MutableList<Int>>()
            val gridKeys = mutableMapOf<Int, Int>()
            val tabKeys = mutableMapOf<Int, Int>()
            val tuneKeys = mutableMapOf<Int, Int>()
            var key = 0
            song.blocks.forEach { block ->
                if (block is ChordProBlock.Transpose) key = block.semitones
                if (block !is ChordProBlock.Section) return@forEach
                block.sungOver?.let { sungOver -> lineKeys.getOrPut(sungOver.ordinal) { mutableListOf() } += List(block.lines.size) { key } }
                block.lines.forEach { line ->
                    when (line) {
                        is ChordProLine.Grid -> if (line.environment !in gridKeys) gridKeys[line.environment] = key
                        is ChordProLine.Tab -> if (line.environment !in tabKeys) tabKeys[line.environment] = key
                        is ChordProLine.Verbatim -> line.tune?.let { tune -> if (tune !in tuneKeys) tuneKeys[tune] = key }
                        else -> Unit
                    }
                }
            }
            return SungKeys(lineKeys, gridKeys, tabKeys, tuneKeys)
        }
    }
}
