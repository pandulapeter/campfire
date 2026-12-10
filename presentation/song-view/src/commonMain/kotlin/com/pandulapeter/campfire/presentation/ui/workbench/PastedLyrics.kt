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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.PastedStanzas
import com.pandulapeter.campfire.chordpro.grid.SongBlock

/** A song's [text] once lyrics were pasted into it on the Visual pane, and whether they were read as a chord sheet ([isConverted]). */
internal data class PastedLyrics(val text: String, val isConverted: Boolean)

/**
 * [text] with [pasted] put into its block [block] before its line [at] (a place among its lines), read as the Text pane
 * reads a paste (`ChordSheetConverter.convertFragment`: chord rows over words set into them, headings made sections).
 * Where that brings sections of its own, they all go after the block, and the block, if it holds no line, goes: a paste
 * into a new song's empty verse gives exactly the song pasted. Otherwise the paste is cut into stanzas
 * (`PastedStanzas`): the first one's lines go into the block at [at], every further one is a verse of its own after it,
 * in order, for the player to rename or cut. Null where nothing was pasted.
 */
internal fun withLyricsPasted(text: String, block: Int, at: Int, pasted: String): PastedLyrics? {
    val converted = ChordSheetConverter.convertFragment(pasted)
    if (converted != null && ChordProSongBlocks.blocksOf(converted).any { it.environment != null || it.recall != null || !it.isLyricSection }) {
        // Laid out as the Text pane lays out a paste, so that its sections stand apart as the song's own do.
        val added = ChordProBlockSections.withFragmentAdded(text, block, ChordProPrettifier.prettify(converted))?.text ?: return null
        val isLeftEmpty = ChordProSongBlocks.blocksOf(added).getOrNull(block)?.isEmptyLyricSection() == true
        return PastedLyrics(if (isLeftEmpty) ChordProSongBlocks.withBlockRemoved(added, block) else added, isConverted = true)
    }
    val isChordPro = converted != null
    val stanzas = PastedStanzas.stanzasOf(converted ?: pasted).ifEmpty { return null }
    var written = ChordProBlockLines.withLinesAdded(text, block, at, stanzas.first(), isChordPro)?.text ?: return null
    var after = block
    stanzas.drop(1).forEach { stanza ->
        val section = ChordProBlockSections.withSectionInserted(written, after, VERSE, label = null) ?: return@forEach
        val added = section.blocks.first()
        written = ChordProBlockLines.withLinesAdded(section.text, added, 0, stanza, isChordPro)?.text ?: section.text
        after = added
    }
    return PastedLyrics(written, isConverted = isChordPro)
}

private fun SongBlock.isEmptyLyricSection() = isLyricSection && recall == null && lines.isEmpty()

private const val VERSE = "verse"
