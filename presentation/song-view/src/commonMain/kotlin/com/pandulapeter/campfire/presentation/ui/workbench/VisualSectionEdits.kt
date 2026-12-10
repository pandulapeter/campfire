/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockEdit

/** An empty lyric section of [environment] labelled [label] after the block [after] (null: before the first), where it stands. */
internal fun LaneEdits.sectionInserted(after: Int?, environment: String, label: String?, breadcrumb: String): Int? =
    blocksAdded(breadcrumb) { current -> ChordProBlockSections.withSectionInserted(current, after, environment, label) }

/** A `{chorus}` after the block [after]. */
internal fun LaneEdits.chorusRepeated(after: Int) {
    println("Visual chorus repeated")
    changeText { current -> ChordProSongBlocks.withChorusRecalled(current, after) }
}

/** The block [block] cut before its line [line], the rest a section of [environment] labelled [label], where it stands. */
internal fun LaneEdits.sectionSplit(block: Int, line: Int, environment: String, label: String?): Int? =
    blocksAdded("Visual section split") { current -> ChordProBlockSections.withBlockSplit(current, block, line, environment, label) }

/** The block [block] merged into the one above it. */
internal fun LaneEdits.sectionMerged(block: Int) {
    println("Visual section merged")
    changeText { current -> ChordProBlockSections.withBlockMerged(current, block)?.text ?: current }
}

/** The chords of the block [source] copied onto the block [target]'s words. */
internal fun LaneEdits.chordsCopied(source: Int, target: Int) {
    println("Visual chords copied")
    changeText { current -> ChordProBlockChords.withChordsCopied(current, source, target) ?: current }
}

/** Writes [edit], logging [breadcrumb] where it added a block: the place of the first block it added, if any. */
private fun LaneEdits.blocksAdded(breadcrumb: String, edit: (String) -> SongBlockEdit?): Int? {
    var added: Int? = null
    changeText { current ->
        val written = edit(current)
        added = written?.blocks?.firstOrNull()
        written?.text ?: current
    }
    if (added != null) println(breadcrumb)
    return added
}
