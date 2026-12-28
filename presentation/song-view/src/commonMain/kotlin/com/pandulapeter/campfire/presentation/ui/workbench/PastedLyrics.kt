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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLimits
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.PastedStanzas
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.presentation.ui.chordProField.songOverTemplate
import com.pandulapeter.campfire.presentation.ui.visual.isEmptyLyricSection

/** A song's [text] once lyrics were pasted into it on the Visual pane, and how the paste was read ([readAs]). */
internal data class PastedLyrics(val text: String, val readAs: PastedAs)

/** How a paste was read: plain words, a chord sheet converted, or ChordPro kept as written. */
internal enum class PastedAs { LYRICS, CHORD_SHEET, CHORDPRO }

/**
 * [text] with [pasted] put into its block [block] before the written line [before] (null: first, `ChordProBlockLines.withLinesAdded`), read as the Text pane
 * reads a paste: ChordPro (`[Am]Words`, a directive; `ChordSheetConverter.isChordPro`) as written, its brackets chords,
 * any other text through `ChordSheetConverter.convertFragment` (chord rows over words set into them, headings made
 * sections), the chords of either taken to be in [notation], the player's, as that pane's field is. Where that brings sections or directives of its own, they all go after the block, and the block, if it holds
 * nothing at all ([isEmptyLyricSection]), goes: a paste into a new song's empty verse gives exactly the song pasted. Otherwise the paste is cut into
 * stanzas (`PastedStanzas`): the first one's lines go into the block there, every further one is a verse of its own
 * after it, in order, for the player to rename or cut. A whole song pasted into a new one takes the template's place
 * ([songOverTemplate]). Null where nothing was pasted.
 */
internal fun withLyricsPasted(text: String, block: Int, before: Int?, pasted: String, notation: ChordNotation): PastedLyrics? {
    val inStandard = { read: String -> ChordProNotation.convertText(read, from = notation, to = ChordNotation.STANDARD) }
    val isWritten = ChordSheetConverter.isChordPro(pasted)
    val converted = if (isWritten || ChordSheetLimits.isTooLong(pasted)) null else ChordSheetConverter.convertFragment(pasted)?.let(inStandard)
    val lyrics = if (isWritten) inStandard(pasted) else pasted
    val readAs = when {
        isWritten -> PastedAs.CHORDPRO
        converted != null -> PastedAs.CHORD_SHEET
        else -> PastedAs.LYRICS
    }
    if (isWritten) songOverTemplate(template = text, pasted = lyrics)?.let { return PastedLyrics(it, readAs) }
    if (isWritten && lyrics.lines().any { ChordProDirectives.isKnownDirective(it.trim()) } || converted != null && converted.hasSections()) {
        // A converted sheet is laid out as the Text pane lays out a paste, so that its sections stand apart as the song's
        // own do; ChordPro is the player's own text, kept as written.
        val fragment = converted?.let(ChordProPrettifier::prettify) ?: lyrics
        val added = ChordProBlockSections.withFragmentAdded(text, block, fragment)?.text ?: return null
        val isLeftEmpty = ChordProSongBlocks.blocksOf(added).getOrNull(block)?.isEmptyLyricSection() == true
        return PastedLyrics(if (isLeftEmpty) ChordProSongBlocks.withBlockRemoved(added, block) else added, readAs)
    }
    val isChordPro = readAs != PastedAs.LYRICS
    val stanzas = PastedStanzas.stanzasOf(converted ?: lyrics).ifEmpty { return null }
    val written = ChordProBlockLines.withLinesAdded(text, block, before, stanzas.first(), isChordPro)?.text ?: return null
    return PastedLyrics(ChordProBlockSections.withVersesAdded(written, block, stanzas.drop(1), isChordPro)?.text ?: written, readAs)
}

private fun String.hasSections() = ChordProSongBlocks.blocksOf(this).any { it.environment != null || it.recall != null || !it.isLyricSection }
