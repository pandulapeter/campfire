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
 * @param areas The Text view's two areas of [text], which the ranges are drawn in.
 * @param styles The text's styles by name ([ChordProBacking.stylesByNameIn]), whose tracks are lit while the loop plays
 *   them, each section playing a style of its own lighting that style's lines.
 */
internal class TextHeardRanges(
    val text: String,
    val heard: List<HeardBar>,
    val ranges: ChordProHeardRanges,
    val areas: BackingDraftAreas,
    val styles: Map<String, BackingStyle> = emptyMap(),
) {

    /**
     * The steps to a beat the playhead counts in: as many as every step of every one of [styles] falls on in a bar of its
     * own meter, so that the step heard is one of the playing style's whichever plays, whatever its meter.
     */
    val stepsPerBeat = playheadStepsPerBeatOf(styles.values)

    companion object {

        /**
         * The ranges of [text], read into [song], its [styles] by name, its tabs heard as [tabs] reads them (the loop's
         * reader, `BackingSource.tabs`), its ABC tunes the loop's [tunes]. Reads the whole text.
         */
        fun of(
            text: String,
            song: ChordProSong,
            styles: Map<String, BackingStyle>,
            tabs: TabPlayer?,
            tunes: Map<Int, PlayableTune> = emptyMap(),
        ) = TextHeardRanges(
            text = text,
            heard = heardBarsOf(song, tabs, tunes),
            ranges = ChordProHeardRanges.of(text),
            areas = BackingDraftAreas.split(text),
            styles = styles,
        )
    }
}

/**
 * The fewest steps to a beat on which each step of each of [styles] falls in a bar of that style's meter: a style of
 * [BackingStyle.resolution] steps to a bar of `beats` beats needs a multiple of `resolution / gcd(resolution, beats)`
 * (two to a beat for eight in 4/4, three for nine in 6/8), so the playhead counts the least common multiple of those.
 */
internal fun playheadStepsPerBeatOf(styles: Collection<BackingStyle>): Int = styles.fold(1) { steps, style ->
    val resolution = style.resolution().coerceAtLeast(1)
    lcmOf(steps, resolution / gcdOf(resolution, style.beats.coerceAtLeast(1)))
}

private tailrec fun gcdOf(a: Int, b: Int): Int = if (b == 0) a else gcdOf(b, a % b)

private fun lcmOf(a: Int, b: Int) = a / gcdOf(a, b) * b

/**
 * What to light while [heardStep] is heard, counted [TextHeardRanges.stepsPerBeat] to a beat: the bar of its grid the
 * loop plays, matched as the chord lane matches it, and where the loop plays a style of the text's own ([heardStyle],
 * null for the automatic one or a built-in), each of that style's tracks' step sounding now, in the pattern bar the loop
 * plays round that track's own pattern (a fill's first, in a bar that plays the fills alone, where the track it fills is
 * not lit), its step counted from the playhead's into the track's own (a coarser track's step lasting several of them).
 */
internal fun heardHighlightsOf(ranges: TextHeardRanges, heardStep: HeardStep, heardStyle: String?): HeardHighlights {
    val bar = ranges.heard.takeIf { it.isNotEmpty() }?.let { heard ->
        heard[heardStep.loopBar.mod(heard.size)].takeIf { it.sung == null && it.isGrid }?.let { ranges.ranges.barRange(it.environment, it.line, it.bar) }
    }
    val style = heardStyle?.let { ChordProBacking.styleNamed(ranges.styles, it) } ?: return HeardHighlights(bar = bar, steps = emptyList())
    // The style heard fits the bar's meter, so its beats are the bar's, which the playhead counted its steps over.
    val barSteps = ranges.stepsPerBeat * style.beats.coerceAtLeast(1)
    val steps = ranges.ranges.tracksOf(style.name).mapIndexedNotNull { index, bars ->
        val track = style.tracks.getOrNull(index) ?: return@mapIndexedNotNull null
        // A fill plays its first bar in a bar that plays the fills, and only there, in place of the track it fills.
        val isFilled = !track.isFill && style.tracks.any { it.fills(track) }
        if (track.isFill != heardStep.isFillBar && (track.isFill || isFilled)) return@mapIndexedNotNull null
        val patternBar = bars.getOrNull(if (track.isFill) 0 else heardStep.barIntoSection.mod(bars.size.coerceAtLeast(1))) ?: return@mapIndexedNotNull null
        patternBar.getOrNull((heardStep.step * patternBar.size / barSteps).coerceAtMost(patternBar.lastIndex))
    }
    return HeardHighlights(bar = bar, steps = steps)
}

/** [highlights], lit in the draft, as they are lit in its [area] of [areas]: each range that area holds, in its text. */
internal fun heardHighlightsIn(areas: BackingDraftAreas, area: BackingDraftAreas.Area, highlights: HeardHighlights) = HeardHighlights(
    bar = highlights.bar?.let { areas.rangeIn(area, it) },
    steps = highlights.steps.mapNotNull { areas.rangeIn(area, it) },
)
