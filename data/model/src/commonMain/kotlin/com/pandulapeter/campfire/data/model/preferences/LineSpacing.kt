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
 * The steps of [UserPreferences.lineSpacing] and [PrintSettings.lineSpacing], each a tenth of a song's own line height.
 * Stored as a step rather than a factor, so that the sliders stop on the same few layouts a song is ever laid out at.
 *
 * The range leans towards tighter, which is what a reader scrolling through a long song asks for. [MIN] is the tightest
 * at which a line still keeps the full height of its text, so a chord never touches the descenders of the lyrics above
 * it; a step tighter, and the lines of a chorded song would overlap.
 */
object LineSpacing {
    const val MIN = -2
    const val MAX = 4
    private const val STEP = 0.1f

    /** What a song's line height is multiplied by at [step], which is kept within [MIN] to [MAX]. */
    fun scaleOf(step: Int) = 1f + step.coerceIn(MIN, MAX) * STEP
}
