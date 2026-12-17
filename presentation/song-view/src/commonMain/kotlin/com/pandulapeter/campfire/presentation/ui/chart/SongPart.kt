/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.chordpro.grid.SongBlock

/**
 * A part of a song as the editor's Visual pane draws it, in the order the text writes it: one of its blocks
 * (`ChordProSongBlocks`), at [block] among them, moved, copied, and removed whole.
 */
@Immutable
sealed interface SongPart {

    val block: Int
    val songBlock: SongBlock

    /** A block holding grids, drawn as the lane's sections at [sections] (indices among [ChordLane.sections]). */
    data class Grids(override val block: Int, override val songBlock: SongBlock, val sections: List<Int>) : SongPart

    /**
     * Any other block: a lyric section ([lyric], `ChordProSungSections`' reading of it, a recall's included), drawn with
     * its lines, or one of nothing sung (a tab, a tune), its head alone.
     */
    data class Lyrics(override val block: Int, override val songBlock: SongBlock, val lyric: LyricSection?) : SongPart
}

/**
 * The parts of a song of [blocks] in order: a block holding a grid [lane] draws is its sections (its lyric lines, if any,
 * left to the text), any other its lyric section among [lyrics], found by its section or a recall by its block.
 */
fun songPartsOf(blocks: List<SongBlock>, lane: ChordLane?, lyrics: List<LyricSection>): List<SongPart> {
    val sectionOfGrid = lane?.sections.orEmpty().withIndex().reversed().associate { (index, section) -> section.environment to index }
    val (recalls, written) = lyrics.reversed().partition { it.isRecall }
    val recallAt = recalls.associateBy { it.block }
    val sectionAt = written.associateBy { it.section }
    return blocks.mapIndexed { index, block ->
        val sections = block.grids.mapNotNull(sectionOfGrid::get)
        if (sections.isNotEmpty()) {
            SongPart.Grids(block = index, songBlock = block, sections = sections)
        } else {
            SongPart.Lyrics(block = index, songBlock = block, lyric = if (block.recall != null) recallAt[block.recall] else sectionAt[block.section])
        }
    }
}
