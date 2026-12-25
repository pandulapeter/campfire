/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.localization

import androidx.compose.ui.unit.LayoutDirection

/**
 * [this] in a first-strong isolate (U+2068 … U+2069): put into a sentence, it takes its direction from its own first
 * strong letter and leaves the sentence's alone, so a Hebrew title keeps its order in an English sentence, a Latin one
 * in a Hebrew sentence, and a title ending in "!" or a number keeps its punctuation on its own side. The marks are drawn
 * as nothing on every platform, but they are characters all the same: text written to a file, printed, copied, or
 * typed into a field takes the plain value, never this. An empty text is left as it is, there being nothing to order.
 *
 * A text put together of isolated parts already (a list of names, a scale's root and name) is ordered by the interface, so
 * in a language written from the right it is isolated as the interface's own ([isolatedInAppDirection]): a first-strong
 * isolate looks past the isolates inside it, finds no letter, and falls back to the left.
 */
internal fun String.isolated() = when {
    isEmpty() -> this
    isAppRightToLeft && any { it in ISOLATES } -> isolatedInAppDirection()
    else -> "$FIRST_STRONG_ISOLATE$this$POP_DIRECTIONAL_ISOLATE"
}

/**
 * [this], a sentence of the interface's, in an isolate of the direction the app's language is written in (U+2067 or U+2066 …
 * U+2069), so that it keeps its order in a text laid out from the other side (a song's of another direction).
 */
fun String.isolatedInAppDirection() = when {
    isEmpty() -> this
    isAppRightToLeft -> "$RIGHT_TO_LEFT_ISOLATE$this$POP_DIRECTIONAL_ISOLATE"
    else -> isolatedLeftToRight()
}

/** [this] in a left-to-right isolate (U+2066 … U+2069), for music (a list of note names) in a sentence of any direction. */
fun String.isolatedLeftToRight() = if (isEmpty()) this else "$LEFT_TO_RIGHT_ISOLATE$this$POP_DIRECTIONAL_ISOLATE"

/**
 * [this] joined with [separator], each part [isolated], so that a separator between two parts of another direction than
 * the line's (an artist and an album in Hebrew under an English interface) stays between them.
 */
fun Iterable<String>.joinIsolated(separator: String) = joinToString(separator) { it.isolated() }

private val isAppRightToLeft get() = currentLanguage.value.layoutDirection == LayoutDirection.Rtl

private const val LEFT_TO_RIGHT_ISOLATE = '\u2066'
private const val RIGHT_TO_LEFT_ISOLATE = '\u2067'
private const val FIRST_STRONG_ISOLATE = '\u2068'
private const val POP_DIRECTIONAL_ISOLATE = '\u2069'
private val ISOLATES = LEFT_TO_RIGHT_ISOLATE..FIRST_STRONG_ISOLATE
