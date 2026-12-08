/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.backing

/** A [BackingStyle] written at another resolution, see [BackingStyle.atResolution]. */
internal object BackingRegrid {

    fun style(style: BackingStyle, steps: Int): BackingStyle {
        if (steps <= 0) return style
        val resolution = style.resolution()
        return style.copy(
            tracks = style.tracks.map { track ->
                val bars = editableBarsOf(track, resolution) ?: return@map track
                val filler = if (track.kind?.isDrum == true) BackingStep.Rest else BackingStep.Hold
                track.copy(pattern = BackingPattern.Steps(bars.map { bar -> bar(bar, steps, filler) }))
            },
        )
    }

    fun dropsSoundingStep(style: BackingStyle, steps: Int): Boolean {
        if (steps <= 0) return false
        val resolution = style.resolution()
        return style.tracks.any { track ->
            editableBarsOf(track, resolution)?.any { bar ->
                bar.withIndex().any { (index, step) -> step.isSounding && index * steps % bar.size != 0 }
            } == true
        }
    }

    /**
     * The bars of [track] where the step grid edits it at [resolution]: a track of an instrument Campfire plays, of steps
     * it can read, every bar dividing into the grid; null for any other, which is left as written.
     */
    private fun editableBarsOf(track: BackingTrack, resolution: Int): List<List<BackingStep>>? {
        if (track.kind == null) return null
        val bars = (track.pattern as? BackingPattern.Steps)?.bars ?: return null
        if (bars.isEmpty() || bars.any { bar -> bar.any { it is BackingStep.Unknown } }) return null
        return bars.takeIf { BackingResolution.fits(bars.map { it.size }, resolution) }
    }

    /**
     * [bar] as [steps] steps over the same time: a new step at the time of one of [bar]'s takes it, and one between them
     * is [filler], which keeps the step before sounding as it did.
     */
    private fun bar(bar: List<BackingStep>, steps: Int, filler: BackingStep): List<BackingStep> = List(steps) { index ->
        if (index * bar.size % steps == 0) bar[index * bar.size / steps] else filler
    }

    private val BackingStep.isSounding get() = this !is BackingStep.Rest && this !is BackingStep.Hold
}
