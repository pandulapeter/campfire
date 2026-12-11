/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.tabs.abcTablature
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading

/**
 * What the Visual pane draws a song's tabs, tunes, and pictures with ([VisualDrawnContent]), as song details draws them:
 * for the reader's [tabs] (their instrument's alone, moved to its strings) in their chord [spelling], each parsed by
 * [songRenderer] from the draft, which is in the standard notation. Nothing is transposed, as nothing else on the pane is.
 */
class VisualContentDrawing internal constructor(
    private val songRenderer: SongRenderer,
    internal val tabs: TabReading?,
    private val spelling: UserPreferences.ChordSpelling,
    private val labels: DefaultSectionLabels,
) {

    internal fun inputsOf(text: String, imageSizes: Map<String, SongImageSize>) =
        SongLyricsInputs(text = text, transposition = 0, spelling = spelling, shouldShowChords = true, labels = labels, tabs = tabs, imageSizes = imageSizes)

    /** The model of [inputs], headed by nothing: the row it stands under already names it. */
    internal fun modelOf(inputs: SongLyricsInputs): SongLyricsModel {
        val song = songRenderer.renderSong(inputs.text, transposition = 0, spelling = inputs.spelling, tabs = inputs.tabs)
        val notation = spelling.notation.toChordNotation()
        return prepareSongLyrics(
            song = song,
            shouldShowChords = true,
            labels = inputs.labels,
            notation = notation,
            notationChords = NotationChordSpelling(
                semitones = song.metadata.transpose,
                preferFlats = spelling.accidentals.toPreferFlats(),
                notation = notation,
                tablature = tabs?.abcTablature(capo = 0),
            ),
            imageSizes = inputs.imageSizes,
        ).withoutHeaders()
    }
}

/** The [VisualContentDrawing] of the reader [preferences] describe, with [songRenderer]; null until they are read. */
@Composable
fun rememberVisualContentDrawing(songRenderer: SongRenderer, preferences: UserPreferences?): VisualContentDrawing? {
    val tabs = rememberTabReading(preferences)
    val labels = rememberDefaultSectionLabels()
    val spelling = preferences?.chordSpelling ?: return null
    return remember(songRenderer, tabs, spelling, labels) {
        VisualContentDrawing(
            songRenderer = songRenderer,
            tabs = tabs,
            spelling = spelling,
            labels = labels,
        )
    }
}

/**
 * What draws the tabs, tunes, and pictures of the Visual pane's song, provided by the song editor; where nothing provides
 * one (the Backing screen), they stay quiet rows.
 */
val LocalVisualContentDrawing = staticCompositionLocalOf<VisualContentDrawing?> { null }
