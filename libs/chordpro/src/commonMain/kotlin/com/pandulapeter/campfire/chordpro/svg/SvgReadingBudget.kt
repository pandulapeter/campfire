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
 * How much of a picture may be read, over which it throws. A shared part counts again each time it is used, as it is read
 * again, so that a small file cannot make a large drawing, or a long wait, of itself.
 */
internal class SvgReadingBudget {

    private var elements = 0
    private var characters = 0
    private var words = 0
    private var dashes = 0

    /** An element is read, whose attributes, rules, and places for elements in it are [length] long. */
    fun readElement(length: Int) {
        if (++elements > MAX_ELEMENTS) throw SvgUnsupportedException()
        read(length)
    }

    fun read(length: Int) {
        characters += length
        if (characters > MAX_CHARACTERS) throw SvgUnsupportedException()
    }

    /** Words of one look are drawn, [length] characters of them: far fewer than of an outline, as each is measured on the main thread. */
    fun drawWords(length: Int) {
        words += length + WORDS_COST
        if (words > MAX_WORDS) throw SvgUnsupportedException()
    }

    /** A line of about [count] dashes is drawn, which is given back as a whole number: each is an outline of its own. */
    fun drawDashes(count: Double): Int {
        if (count > MAX_DASHES - dashes) throw SvgUnsupportedException()
        return count.toInt().also { dashes += it }
    }

    private companion object {
        const val MAX_ELEMENTS = 5_000
        const val MAX_CHARACTERS = 2_000_000
        const val MAX_WORDS = 10_000
        const val MAX_DASHES = 50_000

        /** What words cost to measure however few they are, in characters. */
        const val WORDS_COST = 10
    }
}
