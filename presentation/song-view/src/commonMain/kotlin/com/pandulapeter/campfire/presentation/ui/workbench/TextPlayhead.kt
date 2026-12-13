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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyleKind
import com.pandulapeter.campfire.presentation.ui.chordProField.HeardHighlights
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Text side's playhead: what the loop plays, as ranges of the settled draft. Every state it reads is read by
 * [highlightsIn] alone, which only the field's drawing calls, so a step heard redraws the field and composes nothing.
 */
@Stable
internal class TextPlayhead(
    private val ranges: State<TextHeardRanges?>,
    private val heardStep: State<HeardStep?>,
    private val loop: State<BackingLoop?>,
    private val songStyle: String?,
) {

    /**
     * What to light over the field of the Text view's [area] showing [shown]: nothing while nothing is heard, and nothing
     * while the field holds text other than its area of the draft the ranges were read from (typing not yet rested, or its
     * ranges still being read), rather than a wrong place. A track's step is lit only while the loop plays the song's own
     * style, whose lines the steps are, never in a bar playing a section's style.
     */
    fun highlightsIn(area: BackingDraftAreas.Area, shown: CharSequence): HeardHighlights? {
        val step = heardStep.value ?: return null
        val read = ranges.value?.takeIf { it.areas.textOf(area).contentEquals(shown) } ?: return null
        val heard = loop.value?.styleAt(step.loopBar)
        val lightsTracks = heard?.kind == BackingStyleKind.CUSTOM && heard.name == songStyle
        return heardHighlightsIn(read.areas, area, heardHighlightsOf(read, step, lightsTracks = lightsTracks))
    }
}

/**
 * The [TextPlayhead] of the [settled] draft, its ranges read off the main thread once per settled text, and the step
 * heard counted at the resolution of the song's style's grid (a beat at a time where the draft has no style of its own).
 */
@Composable
internal fun rememberTextPlayhead(settled: BackingDraftReading, player: BackingPlayer): TextPlayhead {
    val loop = player.loop.collectAsStateWithLifecycle()
    val grid = remember(settled.style) { settled.style?.let(::stepGridOf) }
    val beats = grid?.beats ?: settled.timeSignature.beats
    val steps = grid?.steps ?: beats
    val heardStep = rememberHeardStep(heardBeat = player.heardBeat, loop = loop.value, beats = beats, steps = steps)
    // The ranges of the previous text are kept while the next are read: they match no field text meanwhile, so they light nothing.
    val ranges = produceState<TextHeardRanges?>(initialValue = null, settled, steps) {
        value = withContext(Dispatchers.Default) { TextHeardRanges.of(settled.text, settled.song, steps, settled.style, tabs = null) }
    }
    val songStyle = settled.style?.name
    return remember(ranges, heardStep, loop, songStyle) { TextPlayhead(ranges = ranges, heardStep = heardStep, loop = loop, songStyle = songStyle) }
}
