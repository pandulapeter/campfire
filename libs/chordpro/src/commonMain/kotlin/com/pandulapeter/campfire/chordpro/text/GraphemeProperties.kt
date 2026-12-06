/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

/**
 * The properties of a code point that [Graphemes] reads: its Grapheme_Cluster_Break class of UAX #29, whether it is
 * Extended_Pictographic or a conjunct linker or consonant (Indic_Conjunct_Break), and its East Asian width. Common code
 * has no Unicode property tables beyond [Char.category], so the classes are derived from the general category where it
 * says enough and listed by range where it does not; the ranges cover the scripts songs are written in, not every block.
 */
internal object GraphemeProperties {

    enum class Kind { CR, LF, CONTROL, EXTEND, ZWJ, REGIONAL_INDICATOR, PREPEND, SPACING_MARK, L, V, T, LV, LVT, OTHER }

    fun kindOf(codePoint: Int): Kind = when {
        codePoint == 0x0D -> Kind.CR
        codePoint == 0x0A -> Kind.LF
        codePoint == ZWJ -> Kind.ZWJ
        codePoint == ZWNJ -> Kind.EXTEND
        codePoint in 0x1F1E6..0x1F1FF -> Kind.REGIONAL_INDICATOR
        codePoint in 0x1F3FB..0x1F3FF || codePoint in 0xE0020..0xE007F || codePoint in 0xE0100..0xE01EF -> Kind.EXTEND
        codePoint in 0xFF9E..0xFF9F -> Kind.EXTEND
        codePoint == 0x0E33 || codePoint == 0x0EB3 -> Kind.SPACING_MARK
        codePoint in PREPEND -> Kind.PREPEND
        codePoint in 0x1100..0x115F || codePoint in 0xA960..0xA97C -> Kind.L
        codePoint in 0x1160..0x11A7 || codePoint in 0xD7B0..0xD7C6 -> Kind.V
        codePoint in 0x11A8..0x11FF || codePoint in 0xD7CB..0xD7FB -> Kind.T
        codePoint in HANGUL_SYLLABLES -> if ((codePoint - HANGUL_SYLLABLES.first) % 28 == 0) Kind.LV else Kind.LVT
        codePoint >= 0x10000 -> if (codePoint in 0xE0000..0xE0FFF) Kind.CONTROL else Kind.OTHER
        else -> when (codePoint.toChar().category) {
            CharCategory.NON_SPACING_MARK, CharCategory.ENCLOSING_MARK -> Kind.EXTEND
            CharCategory.COMBINING_SPACING_MARK -> Kind.SPACING_MARK
            CharCategory.CONTROL, CharCategory.LINE_SEPARATOR, CharCategory.PARAGRAPH_SEPARATOR, CharCategory.FORMAT,
            CharCategory.SURROGATE,
            -> Kind.CONTROL
            else -> Kind.OTHER
        }
    }

    /**
     * Whether [codePoint] is a virama that joins the consonants on either side into one conjunct (GB9c's InCB=Linker).
     * Gurmukhi and Kannada are added to Unicode's own list: their viramas, too, set the next consonant under the one
     * before, which a cut between the two would draw as a dotted circle. Tamil's pulli shows on its consonant, which is a
     * syllable of its own, as Unicode has it.
     */
    fun isLinker(codePoint: Int) = codePoint in LINKERS

    /** Whether [codePoint] is a consonant of a script with a [isLinker] virama (InCB=Consonant, read as the script's letters). */
    fun isConjunctConsonant(codePoint: Int): Boolean {
        if (codePoint >= 0x10000 || codePoint.toChar().category != CharCategory.OTHER_LETTER) return false
        return LINKERS.any { linker -> linker < 0x10000 && codePoint and BLOCK_MASK == linker and BLOCK_MASK }
    }

    /** Extended_Pictographic, closely enough for the emoji a lyric holds. */
    fun isPictographic(codePoint: Int) = when {
        codePoint < 0xA9 -> false
        codePoint in 0x1F000..0x1FAFF -> codePoint !in 0x1F1E6..0x1F1FF && codePoint !in 0x1F3FB..0x1F3FF
        else -> codePoint == 0xA9 || codePoint == 0xAE || codePoint in 0x2000..0x2BFF && codePoint in PICTOGRAPHIC ||
            codePoint == 0x3030 || codePoint == 0x303D || codePoint == 0x3297 || codePoint == 0x3299 || codePoint in 0x1FC00..0x1FFFD
    }

    /** Whether [codePoint] is East Asian Wide or Fullwidth, drawn two columns wide by a monospace display. */
    fun isWide(codePoint: Int) = codePoint >= 0x1100 && codePoint in WIDE

    private const val ZWJ = 0x200D
    private const val ZWNJ = 0x200C
    private const val BLOCK_MASK = 0x7F.inv()
    private val HANGUL_SYLLABLES = 0xAC00..0xD7A3

    private val LINKERS = setOf(
        0x094D, 0x09CD, 0x0A4D, 0x0ACD, 0x0B4D, 0x0C4D, 0x0CCD, 0x0D4D, 0x1039, 0x17D2, 0x1A60, 0x1B44, 0x1BAB, 0xA9C0,
    )

    private val PREPEND = setOf(0x0600, 0x0601, 0x0602, 0x0603, 0x0604, 0x0605, 0x06DD, 0x070F, 0x0890, 0x0891, 0x08E2, 0x0D4E)

    private val PICTOGRAPHIC = listOf(
        0x203C..0x203C, 0x2049..0x2049, 0x2122..0x2122, 0x2139..0x2139, 0x2194..0x2199, 0x21A9..0x21AA, 0x231A..0x231B,
        0x2328..0x2328, 0x2388..0x2388, 0x23CF..0x23CF, 0x23E9..0x23F3, 0x23F8..0x23FA, 0x24C2..0x24C2, 0x25AA..0x25AB,
        0x25B6..0x25B6, 0x25C0..0x25C0, 0x25FB..0x25FE, 0x2600..0x2605, 0x2607..0x2612, 0x2614..0x2685, 0x2690..0x2705,
        0x2708..0x2712, 0x2714..0x2714, 0x2716..0x2716, 0x271D..0x271D, 0x2721..0x2721, 0x2728..0x2728, 0x2733..0x2734,
        0x2744..0x2744, 0x2747..0x2747, 0x274C..0x274C, 0x274E..0x274E, 0x2753..0x2755, 0x2757..0x2757, 0x2763..0x2767,
        0x2795..0x2797, 0x27A1..0x27A1, 0x27B0..0x27B0, 0x27BF..0x27BF, 0x2934..0x2935, 0x2B05..0x2B07, 0x2B1B..0x2B1C,
        0x2B50..0x2B50, 0x2B55..0x2B55,
    ).let { ranges -> CodePointSet(ranges) }

    private val WIDE = listOf(
        0x1100..0x115F, 0x231A..0x231B, 0x2329..0x232A, 0x23E9..0x23EC, 0x23F0..0x23F0, 0x23F3..0x23F3, 0x25FD..0x25FE,
        0x2614..0x2615, 0x2648..0x2653, 0x267F..0x267F, 0x2693..0x2693, 0x26A1..0x26A1, 0x26AA..0x26AB, 0x26BD..0x26BE,
        0x26C4..0x26C5, 0x26CE..0x26CE, 0x26D4..0x26D4, 0x26EA..0x26EA, 0x26F2..0x26F3, 0x26F5..0x26F5, 0x26FA..0x26FA,
        0x26FD..0x26FD, 0x2705..0x2705, 0x270A..0x270B, 0x2728..0x2728, 0x274C..0x274C, 0x274E..0x274E, 0x2753..0x2755,
        0x2757..0x2757, 0x2795..0x2797, 0x27B0..0x27B0, 0x27BF..0x27BF, 0x2B1B..0x2B1C, 0x2B50..0x2B50, 0x2B55..0x2B55,
        0x2E80..0x303E, 0x3041..0x33FF, 0x3400..0x4DBF, 0x4E00..0x9FFF, 0xA000..0xA4CF, 0xA960..0xA97F, 0xAC00..0xD7A3,
        0xF900..0xFAFF, 0xFE10..0xFE19, 0xFE30..0xFE6F, 0xFF00..0xFF60, 0xFFE0..0xFFE6, 0x16FE0..0x18CFF, 0x1B000..0x1B2FF,
        0x1F004..0x1F004, 0x1F0CF..0x1F0CF, 0x1F18E..0x1F18E, 0x1F191..0x1F19A, 0x1F200..0x1F2FF, 0x1F300..0x1F320,
        0x1F32D..0x1F335, 0x1F337..0x1F37C, 0x1F37E..0x1F393, 0x1F3A0..0x1F3CA, 0x1F3CF..0x1F3D3, 0x1F3E0..0x1F3F0,
        0x1F3F4..0x1F3F4, 0x1F3F8..0x1F43E, 0x1F440..0x1F440, 0x1F442..0x1F4FC, 0x1F4FF..0x1F53D, 0x1F54B..0x1F54E,
        0x1F550..0x1F567, 0x1F57A..0x1F57A, 0x1F595..0x1F596, 0x1F5A4..0x1F5A4, 0x1F5FB..0x1F64F, 0x1F680..0x1F6C5,
        0x1F6CC..0x1F6CC, 0x1F6D0..0x1F6D2, 0x1F6D5..0x1F6D7, 0x1F6DC..0x1F6DF, 0x1F6EB..0x1F6EC, 0x1F6F4..0x1F6FC,
        0x1F7E0..0x1F7EB, 0x1F7F0..0x1F7F0, 0x1F90C..0x1F93A, 0x1F93C..0x1F945, 0x1F947..0x1F9FF, 0x1FA70..0x1FAFF,
        0x20000..0x2FFFD, 0x30000..0x3FFFD,
    ).let { ranges -> CodePointSet(ranges) }

    /** Sorted, disjoint ranges, asked by halving. */
    private class CodePointSet(private val ranges: List<IntRange>) {
        operator fun contains(codePoint: Int): Boolean {
            var low = 0
            var high = ranges.size
            while (low < high) {
                val middle = (low + high) / 2
                val range = ranges[middle]
                when {
                    codePoint < range.first -> high = middle
                    codePoint > range.last -> low = middle + 1
                    else -> return true
                }
            }
            return false
        }
    }
}
