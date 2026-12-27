/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.abc.AbcChordGrid
import com.pandulapeter.campfire.chordpro.abc.AbcTranspositions
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken

/**
 * The rows of the chord grid of [tune] ([AbcChordGrid.linesOf], of the bars [shownNotes] says), its chords named as
 * [spelling] has the page name them, exactly as its staff does; none for a tune with no chord symbol.
 */
fun abcChordRowsOf(tune: AbcTune, spelling: NotationChordSpelling, shownNotes: Map<Int, Boolean> = emptyMap()): List<List<GridToken>> {
    val lines = AbcChordGrid.linesOf(tune.text, shownNotes).ifEmpty { return emptyList() }
    val key = abcKeyOf(tune.text)?.let { "{key: $it}\n" }.orEmpty()
    val song = ChordProParser.parse(key + lines.joinToString(separator = "\n", prefix = "{start_of_grid}\n", postfix = "\n{end_of_grid}"), ChordNotation.STANDARD)
    val semitones = spelling.movedBy(tune.offset + AbcTranspositions.of(tune.text)).namingSemitones
    val shown = ChordProNotation.withAccidentalSigns(ChordProNotation.toNotation(ChordProTransposer.transpose(song, semitones, spelling.preferFlats), spelling.notation))
    return shown.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Grid>().map { it.tokens }
}
