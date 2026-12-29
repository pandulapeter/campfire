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

import com.pandulapeter.campfire.chordpro.text.GraphemeProperties.Kind

/**
 * What a reader sees as one character, and how many columns a monospace display gives it: every module's answer to
 * where a chord may stand in a lyric and which column of a chord sheet a syllable is in.
 *
 * A cluster is an extended grapheme cluster of UAX #29: a letter with its marks (a Devanagari consonant with its vowel
 * sign, a Vietnamese vowel written decomposed), a conjunct (consonant, virama, consonant, in the Indic scripts whose
 * virama joins them, Kannada and Gurmukhi included), a Hangul syllable of jamo, an emoji with its modifiers and the ones it
 * is joined to, a flag of two regional indicators, a surrogate pair, and CR LF. A chord set inside one would cut it in
 * two: the text would be shaped as two runs, a mark drawn on a dotted circle, the chord over the wrong place.
 *
 * A cluster is as wide as its letters and spacing marks: a mark drawn over or under a letter, a joiner, a variation
 * selector, and a jamo that only adds to a syllable take no column, an East Asian wide or fullwidth character takes two,
 * an emoji two, anything else one; a mark with no letter before it is drawn on a circle of its own, one column. A spacing
 * mark (an Indic vowel sign drawn beside its consonant, general category Mc) takes one, as `wcwidth` gives it: chord rows
 * typed over Devanagari, Bengali, Malayalam, and Telugu lyrics land on a word's first letter more often counted so than
 * with it taking none or with every code point taking one, and a column that gives the vowel sign none lands the chords
 * of a long line ever further right of where they were typed. Thai and Lao's am takes one too, as `wcwidth` gives it. The
 * answers need no Unicode tables of the platform: the properties are derived from [Char.category] and listed ranges
 * ([GraphemeProperties]), which common code can read on every target.
 */
public object Graphemes {

    /** Where the cluster that starts at [start] of [text] ends. [start] is taken as a boundary. */
    public fun clusterEnd(text: CharSequence, start: Int): Int = clusterEnd(text, start, limit = text.length)

    /**
     * [clusterEnd], read no further than [limit]: a cluster reaching past it ends there. Enough for whoever asks only
     * whether a cluster reaches past an index, and bounded where a hostile line is one cluster of thousands of marks.
     */
    private fun clusterEnd(text: CharSequence, start: Int, limit: Int): Int {
        if (start >= text.length) return text.length
        // A printable ASCII character is a cluster of its own unless a mark or a joiner follows it, all of which come later.
        if (text[start].code in PRINTABLE_ASCII && (start + 1 == text.length || text[start + 1].code < FIRST_COMBINING_MARK)) return start + 1
        var index = start
        val codePoint = codePointAt(text, index)
        var kind = GraphemeProperties.kindOf(codePoint)
        index += charCount(codePoint)
        if (kind == Kind.CR) return if (index < text.length && text[index] == '\n') index + 1 else index
        if (kind == Kind.LF || kind == Kind.CONTROL) return index
        var regionalIndicators = if (kind == Kind.REGIONAL_INDICATOR) 1 else 0
        var isAfterPictographic = GraphemeProperties.isPictographic(codePoint)
        var isAfterPictographicJoiner = false
        var isInConjunct = GraphemeProperties.isConjunctConsonant(codePoint)
        var hasLinker = false
        while (index < limit) {
            val nextCodePoint = codePointAt(text, index)
            val next = GraphemeProperties.kindOf(nextCodePoint)
            val isConsonant = GraphemeProperties.isConjunctConsonant(nextCodePoint)
            val isPictographic = GraphemeProperties.isPictographic(nextCodePoint)
            val joins = when {
                next == Kind.CR || next == Kind.LF || next == Kind.CONTROL -> false
                kind == Kind.L && (next == Kind.L || next == Kind.V || next == Kind.LV || next == Kind.LVT) -> true
                (kind == Kind.LV || kind == Kind.V) && (next == Kind.V || next == Kind.T) -> true
                (kind == Kind.LVT || kind == Kind.T) && next == Kind.T -> true
                next == Kind.EXTEND || next == Kind.ZWJ || next == Kind.SPACING_MARK -> true
                kind == Kind.PREPEND -> true
                isConsonant && isInConjunct && hasLinker -> true
                kind == Kind.ZWJ && isAfterPictographicJoiner && isPictographic -> true
                kind == Kind.REGIONAL_INDICATOR && next == Kind.REGIONAL_INDICATOR -> regionalIndicators % 2 == 1
                else -> false
            }
            if (!joins) break
            when {
                isConsonant -> {
                    isInConjunct = true
                    hasLinker = false
                }
                GraphemeProperties.isLinker(nextCodePoint) -> hasLinker = hasLinker || isInConjunct
                next == Kind.EXTEND || next == Kind.ZWJ -> Unit
                else -> isInConjunct = false
            }
            isAfterPictographicJoiner = next == Kind.ZWJ && isAfterPictographic
            isAfterPictographic = isPictographic || isAfterPictographic && next == Kind.EXTEND
            regionalIndicators = if (next == Kind.REGIONAL_INDICATOR) regionalIndicators + 1 else 0
            kind = next
            index += charCount(nextCodePoint)
        }
        return index
    }

    /**
     * Where the cluster holding the character at [index] of [text] starts: [index] itself where it is a boundary, else the
     * start of the cluster it is inside, which is where a chord pointing into that cluster belongs. The walk starts from
     * the last whitespace before [index] (at most [LOOKBACK] characters back), which no cluster reaches over.
     */
    public fun clusterStart(text: CharSequence, index: Int): Int {
        if (index <= 0) return 0
        if (index >= text.length) return text.length
        // Nothing below the combining marks joins what is before it but a line feed after a carriage return: the common
        // case answers without a walk.
        if (text[index].code < FIRST_COMBINING_MARK && text[index] != '\n') return index
        var start = index
        while (start > 0 && index - start < LOOKBACK) {
            start--
            if (text[start].isWhitespace()) break
        }
        while (true) {
            val end = clusterEnd(text, start, limit = index + 1)
            if (end > index) return start
            start = end
        }
    }

    /**
     * The first [maxLength] characters of [text] at most, never ending inside a cluster: how a field keeps what is typed or
     * pasted to its limit. A first cluster longer than the limit is cut between two of its characters, never inside one.
     */
    public fun take(text: String, maxLength: Int): String {
        if (text.length <= maxLength) return text
        val end = clusterStart(text, maxLength)
        return text.substring(0, if (end > 0) end else maxLength - if (text[maxLength].isLowSurrogate()) 1 else 0)
    }

    /** Whether a cut of [text] before [index] leaves every cluster whole. */
    public fun isBoundary(text: CharSequence, index: Int): Boolean = clusterStart(text, index) == index

    /** Every boundary of [text] in order, its start and its end included. */
    public fun boundaries(text: CharSequence): IntArray {
        val result = mutableListOf(0)
        var index = 0
        while (index < text.length) {
            index = clusterEnd(text, index)
            result += index
        }
        return result.toIntArray()
    }

    /** The columns a monospace display gives [text] from [start] (a boundary) until [end]. */
    public fun width(text: CharSequence, start: Int = 0, end: Int = text.length): Int {
        var width = 0
        var index = start
        while (index < end) {
            val clusterEnd = clusterEnd(text, index)
            width += clusterWidth(text, index, minOf(clusterEnd, end))
            index = clusterEnd
        }
        return width
    }

    /** The columns of the one cluster of [text] from [start] until [end]. */
    public fun clusterWidth(text: CharSequence, start: Int, end: Int): Int {
        if (end == start + 1 && text[start].code in PRINTABLE_ASCII) return 1
        var width = 0
        var isEmoji = false
        var isEmojiPresentation = false
        var index = start
        while (index < end) {
            val codePoint = codePointAt(text, index)
            val kind = GraphemeProperties.kindOf(codePoint)
            val isWide = GraphemeProperties.isWide(codePoint)
            when {
                kind == Kind.REGIONAL_INDICATOR -> {
                    isEmoji = true
                    isEmojiPresentation = true
                }
                GraphemeProperties.isPictographic(codePoint) -> {
                    isEmoji = true
                    isEmojiPresentation = isEmojiPresentation || isWide || codePoint >= FIRST_EMOJI_PLANE
                }
                codePoint == EMOJI_PRESENTATION -> isEmojiPresentation = true
            }
            width += when {
                isWide -> 2
                kind == Kind.OTHER || kind == Kind.L || kind == Kind.LV || kind == Kind.LVT -> 1
                // Thai and Lao's am (Lo, kept in its consonant's cluster) is drawn as a spacing vowel too.
                kind == Kind.SPACING_MARK -> 1
                else -> 0
            }
            index += charCount(codePoint)
        }
        return when {
            isEmoji -> if (isEmojiPresentation) 2 else 1
            width == 0 && start < end -> when (GraphemeProperties.kindOf(codePointAt(text, start))) {
                Kind.EXTEND, Kind.SPACING_MARK -> 1
                else -> 0
            }
            else -> width
        }
    }

    private fun codePointAt(text: CharSequence, index: Int): Int {
        val high = text[index]
        val low = if (index + 1 < text.length) text[index + 1] else null
        return if (high.isHighSurrogate() && low != null && low.isLowSurrogate()) {
            0x10000 + ((high.code - 0xD800) shl 10) + (low.code - 0xDC00)
        } else {
            high.code
        }
    }

    private fun charCount(codePoint: Int) = if (codePoint >= 0x10000) 2 else 1

    /** How far back [clusterStart] looks for whitespace: longer than any cluster a song holds. */
    private const val LOOKBACK = 256

    private val PRINTABLE_ASCII = 0x20..0x7E

    /** U+0300, the first combining mark: no character before it extends a cluster. */
    private const val FIRST_COMBINING_MARK = 0x0300

    /** Variation Selector-16, which asks for an emoji's coloured, two-column form. */
    private const val EMOJI_PRESENTATION = 0xFE0F

    /** Where the planes of emoji start, almost all drawn as emoji by default. */
    private const val FIRST_EMOJI_PLANE = 0x1F000
}
