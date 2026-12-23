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

import com.pandulapeter.campfire.presentation.ui.chordProField.isArabic

/**
 * How far the words of a chorded line of [text] are drawn above where their line height would put them, towards their
 * chords, the room going under them: a chord has to read as its own line's, not as standing between two. The line keeps
 * its height. In the unit of [fontSize] and [leading], the room the line height leaves around one line's text (below zero
 * where it is less than the text).
 *
 * Even heights do not look even: a font's room above the capitals and below the baseline is empty around a chord's name.
 * Letters of the Arabic script are mostly low and reach under the baseline, so they stand further from their own chords and
 * nearer to the next line's, and are lifted more. A part of the leading is taken too, so that a wider line spacing sets
 * the lines apart rather than the chords from their words, and the tightest one leaves accents clear of a chord's descenders.
 */
internal fun chordedLyricsLift(text: CharSequence, fontSize: Float, leading: Float) =
    (fontSize * (if (text.any { it.isArabic() }) ARABIC_LIFT_PER_EM else LIFT_PER_EM) + leading * LIFTED_LEADING).coerceAtLeast(0f)

private const val LIFT_PER_EM = 0.1f
private const val ARABIC_LIFT_PER_EM = 0.2f
private const val LIFTED_LEADING = 0.25f
