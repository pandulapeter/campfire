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

/** The 8-bit code pages a file that is not UTF-8 is read through. */
internal enum class CodePage { WINDOWS_1252, WINDOWS_1250, ISO_8859_2 }

/**
 * Which code page wrote a file that is not UTF-8. The Central European ones share most of their bytes with Windows-1252,
 * whose letters they read as other letters, so each language is told by letters no Western text holds together, and a file
 * that shows none of them (a short one, or a language's text typed without its accents) is Windows-1252.
 */
internal fun ByteArray.codePage(): CodePage = czechOrSlovakCodePage() ?: CodePage.WINDOWS_1250.takeIf { isRomanian() } ?: hungarianOrPolishCodePage()

/**
 * The code page of a Czech or Slovak file, or null. Its `č`, `ř`, `ě`, `ů`, `ň`, and `ď` are on the bytes of the Western
 * `è`, `ø`, `ì`, `ù`, `ò`, and `ï`, but no Western language writes those beside a `š`, `ž`, `ť`, or `ý`, one of which nearly
 * every song of the two has. A foreign name does bring one into a Western text ("Dušan"), so a letter the two languages never
 * write, or an `à`, `å`, or `è` where they have no `ŕ`, `ĺ`, or `č` (a word of its own, or an `à` or `å` ending one), settles
 * it against them. Italian ends its words in all but two of those letters and has them nowhere else, so one counts only before
 * another letter.
 *
 * ISO-8859-2 has its `š`, `ž`, and `ť` on the bytes of `¹`, `¾`, and `»`, which count only inside a word, where Windows-1250's
 * `ľ` is on the `¾` too, or where words start with both of the first two. The `»` counts only in a file without a `«`, whose
 * closing quote may have lost the space after it.
 */
private fun ByteArray.czechOrSlovakCodePage(): CodePage? {
    var hasSharedByte = false
    var hasYAcute = false
    var hasWindowsLetter = false
    var hasWindowsTCaronInWord = false
    var hasLCaronInWord = false
    var hasIsoLetterInWord = false
    var hasIsoTCaronInWord = false
    var hasOpeningQuote = false
    var hasIsoSAtStart = false
    var hasIsoZAtStart = false
    for (index in indices) {
        val value = this[index].toInt() and 0xFF
        if (value < 0x80) continue
        val isAfterLetter = index > 0 && isLetterByte(index - 1)
        val isBeforeLetter = index < lastIndex && isLetterByte(index + 1)
        val isBeforeSmallLetter = index < lastIndex && isSmallLetterByte(index + 1)
        val isInWord = isAfterLetter && isBeforeSmallLetter
        when (value) {
            // Ś, Ź, ś, ź, and the letters of 0xC0 and up that neither language has, or that Western ones have on the same byte.
            0x8C, 0x8F, 0x9C, 0x9F,
            0xC2, 0xC3, 0xC6, 0xC7, 0xCA, 0xCB, 0xCE, 0xD0, 0xD1, 0xD5, 0xDB, 0xDE,
            0xE2, 0xE3, 0xE6, 0xE7, 0xEA, 0xEB, 0xEE, 0xF0, 0xF1, 0xF5, 0xFB, 0xFE, 0xFF -> return null
            0xC0, 0xC5 -> if (isAfterLetter) hasSharedByte = hasSharedByte || isBeforeLetter else return null
            0xE0, 0xE5 -> if (isInWord) hasSharedByte = true else return null
            0xE8 -> if (isAfterLetter || isBeforeLetter) hasSharedByte = hasSharedByte || isBeforeLetter else return null
            0xC8, 0xCC, 0xCF, 0xD2, 0xD8, 0xD9, 0xEC, 0xEF, 0xF2, 0xF8, 0xF9 -> if (isBeforeLetter) hasSharedByte = true
            0xDD, 0xFD -> hasYAcute = true
            0x8A, 0x8D, 0x8E, 0x9A, 0x9D, 0x9E -> {
                hasWindowsLetter = true
                if (value == 0x9D && isInWord) hasWindowsTCaronInWord = true
            }
            0xAB -> hasOpeningQuote = true
            0xB9, 0xBB, 0xBE -> when {
                value == 0xBB && isInWord -> hasIsoTCaronInWord = true
                isInWord -> {
                    hasIsoLetterInWord = true
                    if (value == 0xBE) hasLCaronInWord = true
                }
                // `¾cup` after a number is a fraction.
                !isAfterLetter && isBeforeSmallLetter && !isDigitByte(index - 1) -> if (value == 0xB9) hasIsoSAtStart = true else if (value == 0xBE) hasIsoZAtStart = true
            }
        }
    }
    return when {
        !hasWindowsLetter && (hasSharedByte || hasYAcute) && (hasIsoLetterInWord || hasIsoTCaronInWord && !hasOpeningQuote || hasIsoSAtStart && hasIsoZAtStart) -> CodePage.ISO_8859_2
        hasSharedByte && (hasWindowsLetter || hasYAcute) || hasWindowsTCaronInWord || hasLCaronInWord && (hasWindowsLetter || hasYAcute) -> CodePage.WINDOWS_1250
        else -> null
    }
}

/**
 * Whether the file is Romanian, in Windows-1250 or in ISO-8859-16, which have its letters on the same bytes (`ş` and `ţ`
 * with a cedilla in the one, with the comma the language writes now in the other). Two of its `ă`, `ţ`, `ş`, and `î` are
 * needed, on the bytes of `ã`, `þ`, `º`, and `î`, of which no Western language has two: a `º` counts only before a letter and
 * not after a digit, a chord's root, or a lone `n`, since Portuguese and Spanish have it at the end of a number ("1º", "nº")
 * and in a diminished chord ("Bºm7").
 */
private fun ByteArray.isRomanian(): Boolean {
    var hasABreve = false
    var hasTCedilla = false
    var hasSCedilla = false
    var hasICircumflex = false
    for (index in indices) {
        when (this[index].toInt() and 0xFF) {
            0x8A, 0x8C, 0x8E, 0x8F, 0x9A, 0x9C, 0x9E, 0x9F -> return false
            0xC0, 0xC5, 0xC6, 0xC8, 0xCA, 0xCC, 0xCF, 0xD0, 0xD1, 0xD2, 0xD5, 0xD8, 0xD9, 0xDB, 0xDD,
            0xE0, 0xE5, 0xE6, 0xE8, 0xEA, 0xEC, 0xEF, 0xF0, 0xF1, 0xF2, 0xF5, 0xF8, 0xF9, 0xFB, 0xFD, 0xFF -> return false
            0xE3 -> hasABreve = true
            0xFE -> hasTCedilla = true
            0xCE, 0xEE -> hasICircumflex = true
            0xBA -> if (index < lastIndex && isSmallLetterByte(index + 1) && !isDigitByte(index - 1) && !isAfterChordOrNumero(index)) hasSCedilla = true
        }
    }
    return listOf(hasABreve, hasTCedilla, hasSCedilla, hasICircumflex).count { it } >= 2
}

/**
 * [codePage] of a file that is not Czech, Slovak, or Romanian: Windows-1250 rather than 1252 where it can only be
 * Hungarian or Polish, and ISO-8859-2 where it is Polish written on the bytes only that one uses. Windows-1250 and 1252 agree on most
 * accented letters and nothing in the bytes says which one wrote them, so only what cannot be anything else counts: the
 * Hungarian double acute (`ő`, `ű`) next to an `á` or `í` somewhere in the text, or a Polish letter (`ą`, `ł`, `ż`, `ź`)
 * right after another letter, where 1252 has `¹`, `³`, `¿` and `Ÿ`, which never follow a letter in Western text.
 * One letter that neither language uses and the Western ones do (`à`, `ã`, `è`, `ä`, `ç`…) settles it for 1252:
 * it is what tells a Portuguese `õ`, a French `û` or an Estonian `õ` from a Hungarian one.
 * ISO-8859-2 puts `ą`, `ś`, `ź` (and their capitals) where 1252 has `±`, `¶`, `¼`, `¡`, `¦` and `¬`, so a file holding none
 * of Windows-1250's own bytes for them is Polish from a Unix tool where one of the small ones stands inside a word. At the
 * end of one, or as a capital, it takes a `ł` or `ż` too: a Western tab has `¦` for its bars (`e¦--0--`, `G¦C`), and a `¶`
 * can end a line.
 * Hungarian is decided first and never written on those bytes, so a Hungarian file reads the same in either.
 */
private fun ByteArray.hungarianOrPolishCodePage(): CodePage {
    var hasDoubleAcute = false
    var hasAcuteAOrI = false
    var hasPolishLetter = false
    var hasIsoPolishLetter = false
    var hasIsoPolishLetterInWord = false
    var hasWindowsPolishLetter = false
    for (index in indices) {
        val value = this[index].toInt() and 0xFF
        when (value) {
            0xE0, 0xE3, 0xE4, 0xE5, 0xE7, 0xE8, 0xEC, 0xF2, 0xF8, 0xF9,
            0xC0, 0xC3, 0xC4, 0xC5, 0xC7, 0xC8, 0xCC, 0xD2, 0xD8, 0xD9 -> return CodePage.WINDOWS_1252
            0xD5, 0xDB, 0xF5, 0xFB -> hasDoubleAcute = true
            0xC1, 0xCD, 0xE1, 0xED -> hasAcuteAOrI = true
            0x8F, 0x9F, 0xA3, 0xA5, 0xAF, 0xB3, 0xB9, 0xBF -> if (index > 0 && isLetterByte(index - 1)) hasPolishLetter = true
            0xA1, 0xA6, 0xAC, 0xB1, 0xB6, 0xBC -> if (index > 0 && isLetterByte(index - 1)) {
                hasIsoPolishLetter = true
                if (value >= 0xB1 && index < lastIndex && isSmallLetterByte(index + 1)) hasIsoPolishLetterInWord = true
            }
        }
        if (value in WINDOWS_1250_POLISH_BYTES) hasWindowsPolishLetter = true
    }
    return when {
        hasDoubleAcute && hasAcuteAOrI -> CodePage.WINDOWS_1250
        !hasWindowsPolishLetter && (hasIsoPolishLetterInWord || hasIsoPolishLetter && hasPolishLetter) -> CodePage.ISO_8859_2
        hasPolishLetter -> CodePage.WINDOWS_1250
        else -> CodePage.WINDOWS_1252
    }
}

/** Where Windows-1250 alone puts Polish letters (`Ś`, `Ź`, `ś`, `ź`, `Ą`, `ą`), bytes ISO-8859-2 gives to none. */
private val WINDOWS_1250_POLISH_BYTES = setOf(0x8C, 0x8F, 0x9C, 0x9F, 0xA5, 0xB9)

/** An ASCII letter, or a byte both code pages put a letter on (0xC0 and up, apart from × and ÷). */
private fun ByteArray.isLetterByte(index: Int): Boolean {
    val value = this[index].toInt() and 0xFF
    return value in 0x41..0x5A || value in 0x61..0x7A || (value >= 0xC0 && value != 0xD7 && value != 0xF7)
}

/** [isLetterByte] of a small letter (0xE0 and up on both code pages, apart from ÷). */
private fun ByteArray.isSmallLetterByte(index: Int): Boolean {
    val value = this[index].toInt() and 0xFF
    return value in 0x61..0x7A || (value >= 0xE0 && value != 0xF7)
}

/** Whether the byte at [index] stands right after a chord's root (`Bºm`, `F#ºadd9`) or the `n` of a number (`nºum`), alone before it. */
private fun ByteArray.isAfterChordOrNumero(index: Int) = index > 0 &&
    (this[index - 1] == '#'.code.toByte() || this[index - 1].toInt().toChar() in "ABCDEFGNn" && (index < 2 || !isLetterByte(index - 2)))

private fun ByteArray.isDigitByte(index: Int) = index >= 0 && this[index] in '0'.code..'9'.code
