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

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProHeardRanges
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chart.HeardBar
import com.pandulapeter.campfire.presentation.ui.chart.heardBarsOf
import com.pandulapeter.campfire.presentation.ui.chordProField.HeardHighlights

/**
 * Where the settled draft [text] writes what its loop plays, worked out once per text: the loop's bars in the order it
 * plays them ([heard], as the chord lane matches them) and the [ranges] of each written bar and step.
 *
 * @param gridSteps The steps of a bar at the style's resolution, which the heard step is counted in.
 * @param areas The Text view's two areas of [text], which the ranges are drawn in.
 * @param isFill Whether each track of the style, by the index [ranges] numbers them with, is a fill, lit only in a bar
 *   that plays the fills.
 * @param isFilled Whether a fill plays in place of each track of the style in a bar that plays the fills, where it is not lit.
 */
internal class TextHeardRanges(
    val text: String,
    val heard: List<HeardBar>,
    val ranges: ChordProHeardRanges,
    val gridSteps: Int,
    val areas: BackingDraftAreas,
    val isFill: List<Boolean> = emptyList(),
    val isFilled: List<Boolean> = emptyList(),
) {

    companion object {

        /**
         * The ranges of [text], read into [song], whose [style]'s steps are counted [gridSteps] to a bar, its tabs heard as
         * [tabs] reads them (the loop's reader, `BackingSource.tabs`), its ABC tunes the loop's [tunes]. Reads the whole text.
         */
        fun of(text: String, song: ChordProSong, gridSteps: Int, style: BackingStyle?, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()) = TextHeardRanges(
            text = text,
            heard = heardBarsOf(song, tabs, tunes),
            ranges = ChordProHeardRanges.of(text, ChordProBacking.styleNameOf(song)),
            gridSteps = gridSteps,
            areas = BackingDraftAreas.split(text),
            isFill = style?.tracks?.map { it.isFill }.orEmpty(),
            isFilled = style?.tracks?.map { track -> !track.isFill && style.tracks.any { it.fills(track) } }.orEmpty(),
        )
    }
}

/**
 * What to light while [heardStep] is heard: the bar of its grid the loop plays, matched as the chord lane matches it, and
 * where [lightsTracks] (the loop plays the text's own style, not the automatic one), each track's step sounding now, in
 * the pattern bar the loop plays round that track's own pattern (a fill's first, in a bar that plays the fills alone, where
 * the track it fills is not lit), its step counted from the grid's resolution into the
 * track's own (a coarser track's step lasting several of the grid's).
 */
internal fun heardHighlightsOf(ranges: TextHeardRanges, heardStep: HeardStep, lightsTracks: Boolean): HeardHighlights {
    val bar = ranges.heard.takeIf { it.isNotEmpty() }?.let { heard ->
        heard[heardStep.loopBar.mod(heard.size)].takeIf { it.sung == null && it.isGrid }?.let { ranges.ranges.barRange(it.environment, it.line, it.bar) }
    }
    val steps = if (!lightsTracks) emptyList() else ranges.ranges.tracks.mapIndexedNotNull { track, bars ->
        // A fill plays its first bar in a bar that plays the fills, and only there, in place of the track it fills.
        val isFill = ranges.isFill.getOrElse(track) { false }
        if (isFill != heardStep.isFillBar && (isFill || ranges.isFilled.getOrElse(track) { false })) return@mapIndexedNotNull null
        val patternBar = bars.getOrNull(if (isFill) 0 else heardStep.barIntoSection.mod(bars.size.coerceAtLeast(1))) ?: return@mapIndexedNotNull null
        patternBar.getOrNull((heardStep.step * patternBar.size / ranges.gridSteps.coerceAtLeast(1)).coerceAtMost(patternBar.lastIndex))
    }
    return HeardHighlights(bar = bar, steps = steps)
}

/** [highlights], lit in the draft, as they are lit in its [area] of [areas]: each range that area holds, in its text. */
internal fun heardHighlightsIn(areas: BackingDraftAreas, area: BackingDraftAreas.Area, highlights: HeardHighlights) = HeardHighlights(
    bar = highlights.bar?.let { areas.rangeIn(area, it) },
    steps = highlights.steps.mapNotNull { areas.rangeIn(area, it) },
)
