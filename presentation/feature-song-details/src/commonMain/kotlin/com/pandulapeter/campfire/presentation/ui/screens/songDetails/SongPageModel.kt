/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import com.pandulapeter.campfire.presentation.ui.songView.rememberSongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.playing.shownSongOf
import com.pandulapeter.campfire.presentation.ui.playing.songReadingOf
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.tabs.abcTablature

/** The model of the song [inputs] give, as [SongDetailsPage] builds it, see [rememberSongLyricsModel]. */
internal fun buildSongLyrics(songRenderer: SongRenderer, inputs: SongLyricsInputs, searchesShapes: Boolean): SongLyricsModel {
    // The scales are read from the song as its file capos it, the capo saying only which shapes the file is written
    // in; the page names the capo it is played at.
    val reading = songRenderer.songReadingOf(inputs.text, inputs.transposition, inputs.tabCapo, inputs.spelling, inputs.tabs, inputs.shapeNames, inputs.inferredChordsKey)
    return prepareSongLyrics(
        song = songRenderer.shownSongOf(reading, inputs.spelling, inputs.tempoOverride, inputs.capoOverride, inputs.inferredKey),
        standardSong = reading.transposed,
        namedSong = reading.named,
        nameCapo = reading.nameCapo,
        namedInferredKey = reading.namedInferredKey,
        shapesKey = reading.shapeNames?.shapesKey,
        inferredKey = inputs.inferredChordsKey,
        shapeCapo = inputs.shapeCapo,
        shouldShowChords = inputs.shouldShowChords,
        isCapoShown = inputs.isCapoShown,
        labels = inputs.labels,
        showsTiming = inputs.showsTiming,
        chordTuning = inputs.chordTuning,
        notation = inputs.spelling.notation.toChordNotation(),
        searchesShapes = searchesShapes,
        suggestsScales = inputs.suggestsScales,
        showsDegrees = inputs.showsDegrees,
        notationChords = notationChordsOf(inputs, transpose = reading.named.metadata.transpose, nameCapo = reading.nameCapo),
        imageSizes = inputs.imageSizes,
        backingText = inputs.text,
        backingTabs = inputs.tabs?.player,
        backingTunes = inputs.tunes,
        offersBacking = inputs.offersBacking,
    )
}

/**
 * How the page's sheet music is moved, its chords named, and its tabs fretted for [inputs]: by the file's [transpose]
 * and the reader's transposition, named [nameCapo] below what sounds, as the lyrics' chords are.
 */
private fun notationChordsOf(inputs: SongLyricsInputs, transpose: Int, nameCapo: Int) = NotationChordSpelling(
    semitones = transpose + inputs.transposition,
    preferFlats = inputs.spelling.accidentals.toPreferFlats(),
    notation = inputs.spelling.notation.toChordNotation(),
    nameCapo = nameCapo,
    tablature = inputs.tabs?.abcTablature(capo = inputs.tabCapo),
)
