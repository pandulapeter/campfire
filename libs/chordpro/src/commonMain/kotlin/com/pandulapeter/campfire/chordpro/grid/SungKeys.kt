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
 * The key in force at every block of this song, a section's lines all being in its block's: the semitones a
 * `{transpose}` after the song has begun moves them by from the key the song opens in, 0 before the first.
 */
internal fun ChordProSong.blockKeys(): List<Int> {
    var key = 0
    return blocks.map { block ->
        if (block is ChordProBlock.Transpose) key = block.semitones
        key
    }
}

/**
 * What moves a grid, a tab, or a tune sung over into the key its section is sung in ([SongPlay.keyChanges]).
 *
 * @param lineKeys The key of every line of each section sung over something, every piece in order, by its ordinal.
 * @param tuneKeys The key each tune opens in, which it arrives performed in, by its environment.
 */
internal class SungKeys private constructor(private val lineKeys: Map<Int, List<Int>>, private val tuneKeys: Map<Int, Int>) {

    /**
     * The [SongPlay.keyChanges] of [play], a section of [lines] sung over it: each bar is in the key of the line heard as
     * it starts ([ChordProSungBars]), since a key change may stand inside the section; the whole play is in the key the
     * section opens in where its chords do not say which line is heard when, and in [recalledIn] where it is a recalled
     * chorus, which is drawn in the one key in force at its recall.
     */
    fun changesOf(play: SongPlay, lines: List<ChordProLine>, recalledIn: Int?): List<Int> {
        val performedIn = (play.source as? PlayedTune)?.let { tuneKeys[it.environment] } ?: 0
        val keys = lineKeys[play.sung].orEmpty()
        var key = recalledIn ?: keys.firstOrNull() ?: 0
        val sungBars = if (recalledIn == null && keys.any { it != key }) ChordProSungBars.of(lines, play.bars) else null
        return play.bars.indices.map { bar ->
            sungBars?.lineAt(bar)?.let { key = keys[it] }
            key - performedIn
        }
    }

    companion object {

        /** The keys of [song], whose blocks are in [blockKeys], or null where they are all in the one it opens in. */
        fun of(song: ChordProSong, blockKeys: List<Int>): SungKeys? {
            if (blockKeys.all { it == 0 }) return null
            val lineKeys = mutableMapOf<Int, MutableList<Int>>()
            val tuneKeys = mutableMapOf<Int, Int>()
            song.blocks.forEachIndexed { index, block ->
                if (block !is ChordProBlock.Section) return@forEachIndexed
                val key = blockKeys[index]
                block.sungOver?.let { sungOver -> lineKeys.getOrPut(sungOver.ordinal) { mutableListOf() } += List(block.lines.size) { key } }
                block.lines.forEach { line -> (line as? ChordProLine.Verbatim)?.tune?.let { tune -> if (tune !in tuneKeys) tuneKeys[tune] = key } }
            }
            return SungKeys(lineKeys, tuneKeys)
        }
    }
}
