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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * A song's backing as its headings show it on song details: each grid's head, and each lyric section's sung over a grid,
 * plays the song's backing from there (or stops it where that section is the one heard); the bar heard is lit, and in a
 * section sung over a grid the chord heard over its syllable. Song details provides one
 * ([LocalGridBacking]) for a song with a grid that has a chord, the Visual pane one that also names each part's style
 * ([onStyleSelected]); the PDF has none.
 *
 * [playStateOf], [isPressedBySpace], [litBar], [heardBeat], [heardSung], and [progressOf] read state, and are read only
 * where they are drawn (the play mark, a line's drawing), so a beat or a bar heard recomposes nothing else.
 *
 * @param playStateOf What the play chip of a heading standing for the place it is handed shows (`songSectionPlayStateOf`).
 * @param heardBars The bars of the song's backing in the order its loop hears them (`SongGridBacking.heard`), by which
 *   the page dims what it has played ([SongPlayOrder]).
 * @param litBar The bar heard where its grid is written, null while none is (a section sung over the grid included).
 * @param heardBeat The beat of this song heard, null while none is: how far into the lit bar the backing is
 *   ([GridBarProgress]).
 * @param heardSung The line and the chord heard in a lyric section sung over a grid, null while none is.
 * @param heardTab The tab's bar heard, in the song or looping alone, null while none is: lit with its moment
 *   ([TabMomentLight]).
 * @param progressOf How far the section a heading stands for has played, from 0 to 1, the bar heard counted as far as
 *   it is handed (`songSectionProgressOf`), null while it is not the one heard: drawn on its pill ([sectionProgress]).
 * @param styleOf The style a place plays (a grid's, the first of several), or null for one that plays nothing.
 * @param isPressedBySpace Whether Space presses the play chip of a place (`KeyShortcut.PLAY`), which its tooltip then names.
 * @param isPlayable Whether a place's heading has a play chip: everywhere on song details, and on the song editor's
 *   Visual pane everywhere but a tab's, whose loop plays no tab.
 * @param onPlayStop Plays the song from the first bar of the place it is handed, or stops it where its chip shows stop.
 * @param onStyleSelected Opens the song's styles for the place a head stands for, which a chip naming its style does
 *   beside the play chip: the editor's Visual pane's alone, song details only playing the styles (null, no chip).
 */
@Stable
class GridBacking(
    val playStateOf: (place: BackingPlace) -> BackingPlayState,
    val heardBars: List<SongHeardBar>,
    val litBar: () -> SongHeardBar?,
    val heardBeat: () -> MetronomeBeat?,
    val heardSung: () -> SungHeard?,
    val heardTab: () -> TabHeard?,
    val progressOf: (place: BackingPlace, barFraction: Float) -> Float?,
    val styleOf: (place: BackingPlace) -> SongGridStyle?,
    val isPressedBySpace: (place: BackingPlace) -> Boolean,
    val isPlayable: (place: BackingPlace) -> Boolean,
    val onPlayStop: (place: BackingPlace) -> Unit,
    val onStyleSelected: ((place: BackingPlace) -> Unit)?,
)

/** The backing of the song drawn, see [GridBacking]. */
val LocalGridBacking = compositionLocalOf<GridBacking?> { null }

/**
 * Whether the ABC tunes of the song drawn are still to be heard (`rememberPlayableTunes`), which a tune's heading waits
 * for with a play chip that cannot be pressed yet, rather than with none: a chip arriving a moment after the page
 * moves the eye more than one that was there. Song details provides it beside [LocalGridBacking].
 */
val LocalTunesPending = compositionLocalOf { false }

/**
 * The grid environment these lines start in, where the song drawn has a backing that plays it ([LocalGridBacking]);
 * null for lines of no grid, and wherever no backing is drawn.
 */
@Composable
internal fun List<ChordProLine>.backedGridEnvironment(): Int? {
    val environment = firstNotNullOfOrNull { (it as? ChordProLine.Grid)?.environment } ?: return null
    return environment.takeIf { LocalGridBacking.current?.styleOf(BackingPlace.Grids(listOf(it))) != null }
}

/**
 * The tab environment these lines start in, where the song drawn has a backing that plays it or names its style
 * ([LocalGridBacking]); null for lines of no tab, and wherever no backing is drawn.
 */
@Composable
internal fun List<ChordProLine>.backedTabEnvironment(): Int? {
    val environment = (firstOrNull() as? ChordProLine.Tab)?.environment ?: return null
    return environment.takeIf { LocalGridBacking.current?.styleOf(BackingPlace.Tab(it)) != null }
}

/**
 * What a section's heading plays (and on the Visual pane picks the style of), where the song drawn has a backing that plays it: the
 * section's own grids where it is nothing but grids (several each headed by a row of their own besides, [headedGrids]), else every lone unnamed row among its lyrics ([SectionItem.RunSlot.isFoldable]
 * false), which has no heading of its own and would otherwise have no play button, else the grid the section is sung
 * over ([RenderSection.Lines.sung]); null for none. The heading is the section's, so a verse written as a grid row over
 * each of its lines plays and styles as one verse. A run of a grid with a heading of its own is not the section's: its
 * heading plays it. A section of one tab alone (a paragraph headed "Tab", an intro holding a riff) plays that tab, and an
 * ABC tune's the tune ([BackingPlace.Tune]), also while the song's tunes are still to be heard ([LocalTunesPending]),
 * with or without a backing of anything else.
 */
@Composable
internal fun RenderSection.Lines.headedBackingPlace(): BackingPlace? {
    val backing = LocalGridBacking.current
    val areTunesPending = LocalTunesPending.current
    if (backing == null && !areTunesPending) return null
    return remember(this, backing, areTunesPending) {
        // A block of tunes parted by blank lines has no one kind, which folding reads, yet is the tunes' own section.
        val isTunes = lines.all { it is ChordProLine.Verbatim || it is ChordProLine.Blank } && lines.any { it is ChordProLine.Verbatim }
        if (wholeFoldableKind == FoldableKind.VERBATIM || isTunes) {
            val tune = sectionItems.firstNotNullOfOrNull { (it as? SectionItem.RunSlot)?.tune }
            return@remember tune?.text?.let(BackingPlace::Tune)?.takeIf { areTunesPending || backing?.styleOf(it) != null }
        }
        if (backing == null) return@remember null
        if (wholeFoldableKind == FoldableKind.TAB) {
            val tab = lines.firstNotNullOfOrNull { (it as? ChordProLine.Tab)?.environment }
            return@remember tab?.let(BackingPlace::Tab)?.takeIf { backing.styleOf(it) != null }
        }
        val environments = when (wholeFoldableKind) {
            FoldableKind.GRID -> lines.mapNotNull { (it as? ChordProLine.Grid)?.environment }.distinct()
            null -> sectionItems.asSequence()
                .filterIsInstance<SectionItem.RunSlot>()
                .filter { it.kind == FoldableKind.GRID && !it.isFoldable }
                .mapNotNull { slot -> slot.run.firstNotNullOfOrNull { (it as? ChordProLine.Grid)?.environment } }
                .distinct()
                .toList()
        }.filter { backing.styleOf(BackingPlace.Grids(listOf(it))) != null }
        when {
            environments.isNotEmpty() -> BackingPlace.Grids(environments)
            else -> sung?.let { BackingPlace.Sung(it, sungOccurrence) }?.takeIf { backing.styleOf(it) != null }
        }
    }
}
