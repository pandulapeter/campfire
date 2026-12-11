/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.chords.selectShape
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning

/**
 * What a song's Chords section needs beyond the song: the instrument in the player's hands and the tuning it is in,
 * which its pill names, the tuning the diagrams are drawn for, the shapes the player chose in it (under its
 * [ChordTuning.voicingKey]), and what its diagrams and its pill do. Song details draws them in its dock.
 *
 * @param tuning The tuning the diagrams are drawn for, null for an instrument without shapes, which draws none.
 *
 * @param onChordClicked Opens the sheet of the chord a diagram was tapped on, by the name the page shows it with; null in
 * read only mode (performance mode, or a song read from an archived setlist), which takes the controls off the page.
 * @param onInstrumentClicked Opens the sheet of the instrument, from its pill in song details' dock;
 * offered in read only mode too, since it changes this device's preference rather than the song or the setlist.
 * @param onTuningClicked Opens the sheet of the instrument's tuning, from the pill's half after the instrument's.
 * @param notation The reader's notation: what the pill names a tuning's note in.
 */
@Immutable
data class ChordDiagrams(
    val tuning: ChordTuning?,
    val instrument: UserPreferences.Instrument = UserPreferences.Instrument.GUITAR,
    val instrumentTuning: InstrumentTuning? = null,
    val storedShapes: Map<String, String> = emptyMap(),
    val onChordClicked: ((chordName: String) -> Unit)? = null,
    val onInstrumentClicked: (() -> Unit)? = null,
    val onTuningClicked: (() -> Unit)? = null,
    val notation: ChordNotation = ChordNotation.STANDARD,
)

/** The cells of [chords], each with the shape [selectShape] picks for it. */
internal fun chordCellsOf(chords: List<SongChord>, tuning: ChordTuning, storedShapes: Map<String, String>) = chords.map { chord ->
    ChordCell(
        name = chord.name,
        letterName = chord.letterName,
        degree = chord.degree,
        keyName = chord.keyName,
        tuning = tuning,
        root = chord.chord.root,
        selection = selectShape(chord, tuning, storedShapes),
        capo = chord.capo,
    )
}

/**
 * The cells of [chords] in [tuning], or null while they were collected for another one ([collectedFor]): a model is
 * rebuilt away from the main thread when the tuning changes, and its chords carry the shapes of the tuning they were
 * collected for, which drawn on another tuning's strings are other chords.
 */
internal fun chordCellsOf(chords: List<SongChord>, collectedFor: ChordTuning?, tuning: ChordTuning, storedShapes: Map<String, String>) =
    if (collectedFor != tuning) null else chordCellsOf(chords, tuning, storedShapes)

/**
 * For each `{chord}` of [song], which is in the standard notation, the index of its chord in [chords], collected from the
 * same song, or -1 where it is not among them.
 */
internal fun placedChordsOf(song: ChordProSong, chords: List<SongChord>): List<Int> = song.blocks.filterIsInstance<ChordProBlock.ChordDiagram>().map { diagram ->
    chords.indexOfFirst { (it.spelling ?: it.name) == diagram.name }.takeIf { it >= 0 }
        ?: ChordProChords.parse(diagram.name)?.let { chord -> chords.indexOfFirst { it.spelling != null && it.chord == chord } }
        ?: -1
}

/** [sections] with the diagrams a `{chord}` asks for given their cells out of [cells], those of the song's chords. */
internal fun withPlacedDiagrams(sections: List<RenderSection>, cells: List<ChordCell>): List<RenderSection> = sections.mapNotNull { section ->
    if (section !is RenderSection.Chords || section.isWholeSong) return@mapNotNull section
    // A diagram standing in the song is under no heading of a key's chords.
    section.copy(cells = section.places.mapNotNull { cells.getOrNull(it)?.copy(keyName = null) }).takeIf { it.cells.isNotEmpty() }
}

/**
 * [cells], those of the Chords section, without the ones a `{chord}` of [sections] draws where it stands: a diagram the
 * song places itself is on the page already, told by name and tuning.
 */
internal fun withoutPlacedCells(cells: List<ChordCell>, sections: List<RenderSection>): List<ChordCell> {
    val placed = sections.filterIsInstance<RenderSection.Chords>().filterNot { it.isWholeSong }.flatMap { it.cells }.map { it.name to it.tuning }.toSet()
    return if (placed.isEmpty()) cells else cells.filterNot { (it.name to it.tuning) in placed }
}

/**
 * [sections] with the Chords section first: the diagrams are part of how the song is played. None where there is no
 * chord to draw ([cells] empty: a song without chords, or an instrument without shapes).
 */
internal fun withChordsSection(
    sections: List<RenderSection>,
    cells: List<ChordCell>,
): List<RenderSection> = listOfNotNull(RenderSection.Chords(cells = cells).takeIf { cells.isNotEmpty() }) + sections
