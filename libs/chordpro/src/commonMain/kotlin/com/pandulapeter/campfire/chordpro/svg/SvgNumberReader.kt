/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

/**
 * Reads the numbers SVG writes one after another, apart by whitespace, a comma, or nothing where the next one's sign or
 * decimal point says that it begins (`10-5.5.5`). A number is digits only as SVG has them, never `NaN` or `1f`, and one
 * further from 0 than [LIMIT] is none: no picture of a song is that large, and what is drawn from it must stay finite.
 */
internal class SvgNumberReader(private val text: String) {

    var position = 0
        private set

    val isAtEnd get() = position >= text.length

    fun peek() = text[position]

    fun skip() {
        position++
    }

    fun skipWhitespace() {
        while (!isAtEnd && peek().isWhitespace()) position++
    }

    /** Past whitespace with at most one comma in it. */
    fun skipSeparator() {
        skipWhitespace()
        if (!isAtEnd && peek() == ',') {
            position++
            skipWhitespace()
        }
    }

    /** The number at [position], which moves past it, or null where none stands. */
    fun number(): Float? {
        val start = position
        if (!isAtEnd && (peek() == '-' || peek() == '+')) position++
        var digits = skipDigits()
        if (!isAtEnd && peek() == '.') {
            position++
            digits += skipDigits()
        }
        if (digits == 0) return null
        if (!isAtEnd && (peek() == 'e' || peek() == 'E')) {
            val exponent = position++
            if (!isAtEnd && (peek() == '-' || peek() == '+')) position++
            // An `e` with no digits after it is a unit's (`2em`).
            if (skipDigits() == 0) position = exponent
        }
        return text.substring(start, position).toFloatOrNull()?.takeIf(::isReadable)
    }

    /** One of an arc's two flags, a single digit which the next number may follow at once (`a1 1 0 01.5 0`). */
    fun flag(): Boolean? = when (if (isAtEnd) null else peek()) {
        '0' -> false
        '1' -> true
        else -> null
    }.also { if (it != null) position++ }

    private fun skipDigits(): Int {
        val start = position
        while (!isAtEnd && peek() in '0'..'9') position++
        return position - start
    }

    companion object {
        private const val LIMIT = 1_000_000f

        /** Whether [number] is one a picture may hold, which an infinite one and one that is no number are not either. */
        fun isReadable(number: Float) = number in -LIMIT..LIMIT

        /** Every number of [text], or null where it holds anything else. */
        fun numbersOf(text: String): List<Float>? {
            val reader = SvgNumberReader(text)
            val numbers = mutableListOf<Float>()
            reader.skipWhitespace()
            while (!reader.isAtEnd) {
                numbers += reader.number() ?: return null
                reader.skipSeparator()
            }
            return numbers
        }
    }
}
