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
 * The runs of [text] a line may be broken between, each without the blanks around it: its words, and for the scripts that
 * write none (Chinese, Japanese, Thai) as well as for a word too long for any screen, pieces of them.
 */
internal fun unbreakableRunsOf(text: String): List<IntRange> = buildList {
    var start = -1
    for (index in 0..text.length) {
        val isBlank = index == text.length || text[index] == ' '
        if (start >= 0 && (isBlank || isBrokenBefore(text, start, index))) {
            add(start until index)
            start = -1
        }
        if (start < 0 && !isBlank) start = index
    }
}

private fun isBrokenBefore(text: String, start: Int, index: Int): Boolean {
    val character = text[index]
    if (character.isLowSurrogate() || character.isMark() || character in CLOSING_PUNCTUATION || character == ZERO_WIDTH_JOINER) return false
    val before = text[index - 1]
    if (before == ZERO_WIDTH_JOINER || before in OPENING_PUNCTUATION) return false
    return character.isIdeographic() || before.isIdeographic() || index - start >= LONGEST_RUN
}

private fun Char.isMark() = category == CharCategory.NON_SPACING_MARK || category == CharCategory.COMBINING_SPACING_MARK || category == CharCategory.ENCLOSING_MARK

/** Kana and the ideographs, broken between any two of them. Korean is written with blanks and broken at those. */
private fun Char.isIdeographic() = this in '\u3040'..'\u30FF' || this in '\u3400'..'\u4DBF' || this in '\u4E00'..'\u9FFF' || this in '\uF900'..'\uFAFF'

/** Whether a line broken after this run is broken where the singer breathes. */
internal fun String.endsPhrase(run: IntRange) = this[run.last] in PHRASE_ENDS

private const val PHRASE_ENDS = ",.;:!?…–—،؛؟、。！？"
private const val CLOSING_PUNCTUATION = ",.;:!?…)]}»”’、。！？）」』】〉》ーぁぃぅぇぉっゃゅょァィゥェォッャュョ"
private const val OPENING_PUNCTUATION = "([{«“‘（「『【〈《"
private const val ZERO_WIDTH_JOINER = '\u200D'
private const val LONGEST_RUN = 24
