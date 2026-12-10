/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/** Whether the style is written for [timeSignature]'s meter, the only one it is arranged over. */
fun BackingStyle.fits(timeSignature: TimeSignature) = beats == timeSignature.beats && unit == timeSignature.unit

/**
 * The style a grid in [timeSignature] plays: [style] where it is written for that meter and this version can play it
 * ([BackingStyle.needsNewerVersion]), and otherwise, or where none is named, the automatic one ([automaticStyleOf]), so
 * a backing never falls silent for a style of another meter, nor plays one it cannot read as written.
 */
fun playedStyleOf(style: BackingStyle?, timeSignature: TimeSignature) =
    style?.takeIf { it.fits(timeSignature) && !it.needsNewerVersion } ?: automaticStyleOf(timeSignature)

/**
 * The style a grid plays where its song names none that fits: a waltz in 3/4 and 6/8 (the bass on the bar's first beat,
 * and in 6/8 the fifth on its second group, the guitar struck on the others), and in any other meter a guitar following
 * the grid's strum row, which is a plain strum, down on every beat, in a bar the row says nothing of.
 */
fun automaticStyleOf(timeSignature: TimeSignature): BackingStyle {
    val tracks = when ("${timeSignature.beats}/${timeSignature.unit}") {
        "3/4" -> listOf(
            BackingTrack(name = null, instrument = BackingInstrument.BASS.id, pattern = steps(root, rest, rest)),
            BackingTrack(name = null, instrument = BackingInstrument.GUITAR.id, pattern = steps(rest, hit, hit)),
        )
        "6/8" -> listOf(
            BackingTrack(name = null, instrument = BackingInstrument.BASS.id, pattern = steps(root, rest, rest, fifth, rest, rest)),
            BackingTrack(name = null, instrument = BackingInstrument.GUITAR.id, pattern = steps(rest, hit, hit, rest, hit, hit)),
        )
        else -> listOf(BackingTrack(name = null, instrument = BackingInstrument.GUITAR.id, pattern = BackingPattern.Strum))
    }
    return BackingStyle(name = AUTOMATIC_STYLE_NAME, tracks = tracks, beats = timeSignature.beats, unit = timeSignature.unit)
}

private fun steps(vararg steps: BackingStep) = BackingPattern.Steps(listOf(steps.toList()))

private val rest = BackingStep.Rest
private val hit = BackingStep.Hit(isAccent = false)
private val root = BackingStep.Note(BackingRole.ROOT)
private val fifth = BackingStep.Note(BackingRole.FIFTH)

/** Never written into a file: the automatic style is what plays where a song names none. */
private const val AUTOMATIC_STYLE_NAME = "automatic"
