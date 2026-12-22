/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.library

/**
 * Whether a code point above U+FFFF is a letter a name keeps. Common Kotlin knows no category for one, and nearly
 * everything up there is letters and ideographs; what is not is a few blocks of symbols, which become separators the
 * way an emoji always has: musical symbols, the mathematical alphanumerics (styled Latin, which only NFKC would fold
 * back), the emoji, cards and pictographs of U+1F000 on, and planes 14 to 16 (tags, variation selectors, private use).
 */
internal fun isSupplementaryLetter(codePoint: Int) = codePoint !in 0x1D000..0x1D24F && codePoint !in 0x1D400..0x1D7FF &&
    codePoint !in 0x1F000..0x1FFFF && codePoint < 0xE0000

/**
 * The small letter of a capital above U+FFFF, or [codePoint] itself: the bicameral scripts of that range as Unicode
 * 15 has them, which is what the JVM the desktop ships compares by.
 */
internal fun lowercaseSupplementary(codePoint: Int) = when (codePoint) {
    in 0x10400..0x10427 -> codePoint + 0x28
    in 0x104B0..0x104D3 -> codePoint + 0x28
    in 0x10570..0x1057A, in 0x1057C..0x1058A, in 0x1058C..0x10592, in 0x10594..0x10595 -> codePoint + 0x27
    in 0x10C80..0x10CB2 -> codePoint + 0x40
    in 0x118A0..0x118BF -> codePoint + 0x20
    in 0x16E40..0x16E5F -> codePoint + 0x20
    in 0x1E900..0x1E921 -> codePoint + 0x22
    else -> codePoint
}
