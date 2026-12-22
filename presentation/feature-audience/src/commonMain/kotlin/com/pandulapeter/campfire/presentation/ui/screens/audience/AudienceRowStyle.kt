/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

/**
 * How a row of the audience screen is set, in proportion to the page's one text size, the size of the words sung: the
 * [scale] of its own text and the [height] the row takes. Everything beside the words is smaller than them, since what an
 * audience reads from the back of a room is the words, and each of these takes room from them.
 */
internal enum class AudienceRowStyle(val scale: Float, val height: Float) {
    LYRICS(scale = 1f, height = 1.26f),
    CHORDS(scale = 0.8f, height = 1.1f),
    NOTE(scale = 0.66f, height = 0.95f),
    HEADING(scale = 0.5f, height = 0.76f),
    TITLE(scale = 1f, height = 1.2f),
    ARTIST(scale = 0.5f, height = 0.9f),
}

/** The chords over a row, in proportion to the page's text size as [AudienceRowStyle] is. */
internal object AudienceChordStyle {

    const val SCALE = 0.72f
    const val HEIGHT = 0.86f

    /** The least room between two chords, without which their names would read as one. */
    const val GAP = 0.35f
}
