/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_cut
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.LayoutBudget
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel
import com.pandulapeter.campfire.presentation.ui.songView.model.chordCellsOf
import com.pandulapeter.campfire.presentation.ui.songView.model.withPlacedDiagrams
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell

/**
 * The sections [SongLyrics] shows of [model]: its own, the diagrams its `{chord}`s ask for drawn as [chordDiagrams] says,
 * in the song's chords' shapes. Song details draws the song's chords and scales in its dock, so the song starts at its
 * first line.
 *
 * A song too long to be laid out whole (see [LayoutBudget]) ends in a comment saying so: the file is whole, and the editor
 * shows it all. It is a section as any other is, so that it is read where the song stops however it is turned, and stepped to.
 */
@Composable
internal fun rememberShownSections(model: SongLyricsModel, chordDiagrams: ChordDiagrams?): List<RenderSection> {
    val cutNotice = if (model.isCut) RenderSection.Comment(text = stringResource(Res.string.song_details_cut), style = CommentStyle.PLAIN, isCutNotice = true) else null
    if (cutNotice == null && model.sections.none { it is RenderSection.Chords }) return model.sections
    val cells = rememberChordCells(model, chordDiagrams)
    return remember(model.sections, cells, cutNotice) { withPlacedDiagrams(model.sections, cells) + listOfNotNull(cutNotice) }
}

/**
 * The diagrams of [model]'s chords as [chordDiagrams] asks for them, none where it is null: the song's chords in the
 * player's shapes.
 */
@Composable
fun rememberChordCells(model: SongLyricsModel, chordDiagrams: ChordDiagrams?): List<ChordCell> {
    // The cells last built are drawn on while the model for a new tuning is still being built, so that a tuning picked
    // crossfades once, from the old shapes to the new, rather than through the old shapes drawn on the new strings.
    // Not a state: nothing is redrawn because of it.
    val lastCells = remember { LastChordCells() }
    val cells = remember(model, chordDiagrams?.tuning, chordDiagrams?.storedShapes) {
        songChordCellsOf(model, chordDiagrams) ?: lastCells.value
    }
    lastCells.value = cells
    return cells
}

/**
 * The cells [rememberChordCells] draws for [model] as [chordDiagrams] asks for them, none where it is null or has no
 * tuning to draw in; null while the model's chords are still collected for another tuning.
 */
fun songChordCellsOf(model: SongLyricsModel, chordDiagrams: ChordDiagrams?): List<ChordCell>? = when {
    chordDiagrams == null -> emptyList()
    else -> chordDiagrams.tuning?.let { tuning -> chordCellsOf(model.chords, model.chordTuning, tuning, chordDiagrams.storedShapes) } ?: emptyList()
}

/** The cells [rememberChordCells] last built. */
private class LastChordCells(var value: List<ChordCell> = emptyList())
