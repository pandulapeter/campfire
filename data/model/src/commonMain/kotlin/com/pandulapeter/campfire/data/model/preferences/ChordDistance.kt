/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The steps of [UserPreferences.chordDistance] and [PrintSettings.chordDistance]: how much further than at first a song's
 * chords stand from the words under them. Stored as a step, as [LineSpacing] is, so that the sliders stop on the same few layouts.
 *
 * Only further: nearer, a chord's descenders would reach the accents of its words at the tightest line spacing. At [MAX] a
 * chord is still nearer its own words than the line above, even in a PDF, whose lines are closer than the screen's.
 */
object ChordDistance {
    const val MIN = 0
    const val MAX = 4
    private const val STEP = 0.075f

    /** The room [step], which is kept within [MIN] to [MAX], adds between a chord and its words, as a part of the text's size. */
    fun emsOf(step: Int) = step.coerceIn(MIN, MAX) * STEP
}
