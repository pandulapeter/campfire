/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/**
 * Persian text as its labels, headings, and numbers are matched, since pages type them with the digits and letters of
 * either the Persian or the Arabic keyboard. For matching only: lyrics, titles, and credits keep the characters their page
 * wrote, which in an Arabic or Urdu song are the right ones.
 */
internal object ChordSheetPersianText {

    /**
     * [text] with its Persian and Arabic-Indic digits as ASCII ones, and Arabic yeh and kaf as the Persian letters. Each
     * character stands for one, so a place in the result is the same place in [text].
     */
    fun folded(text: String): String = if (text.none { folded(it) != it }) text else buildString(text.length) { text.forEach { append(folded(it)) } }

    /** Whether [c] is a space or a direction mark, which a right-to-left editor may leave around a colon or at a line's end. */
    fun isSpaceOrMark(c: Char): Boolean = c.isWhitespace() || c == '‎' || c == '‏' || c == '؜'

    private fun folded(c: Char): Char = when (c) {
        in '۰'..'۹' -> '0' + (c - '۰')
        in '٠'..'٩' -> '0' + (c - '٠')
        'ي' -> 'ی'
        'ك' -> 'ک'
        else -> c
    }
}
