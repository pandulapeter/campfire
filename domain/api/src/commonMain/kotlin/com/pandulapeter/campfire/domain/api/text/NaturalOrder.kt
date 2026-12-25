/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.text

/**
 * The order of two texts already folded for sorting ([NormalizeTextUseCase]): character by character, as the alphabets
 * have them ([alphabetPlace]), except that where both hold a run of decimal digits of one script at the same place, the
 * runs are compared by their value, so "ohio 2" comes before "ohio 10" and "2pac" before "10cc". Any script's digits
 * count (`Char.isDigit`): "۲" before "۱۰" in Persian digits as "2" before "10". Two runs in different scripts' digits
 * ("10" and "９") are compared as the characters they are, like a digit against a letter: every script's ten digits stand
 * together in code order, so a number has one place among the other characters whatever its value, and the order has no
 * cycles. Never compare digits of different scripts by value: a sort handed an order with a cycle may throw.
 *
 * A run is compared without parsing it into a number, so a run of any length works: leading zeros skipped, the longer
 * remaining run the larger, then digit by digit. Two runs of one value ("7" and "007") tie there and are told apart
 * only once the rest of both texts ties, the fewer leading zeros first, so two different texts never compare equal
 * and the order is total (a section stays one run of the list). It allocates nothing: the songs list compares about
 * 3,000 × 12 pairs per sort.
 */
object NaturalOrder : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        var tieBreak = 0
        while (i < a.length && j < b.length) {
            val charA = a[i]
            val charB = b[j]
            if (charA.isDigit() && charB.isDigit() && charA.zero() == charB.zero()) {
                val zero = charA.zero()
                val endA = a.runEnd(i, zero)
                val endB = b.runEnd(j, zero)
                var startA = i
                while (startA < endA && a[startA] == zero) startA++
                var startB = j
                while (startB < endB && b[startB] == zero) startB++
                val lengthA = endA - startA
                val lengthB = endB - startB
                if (lengthA != lengthB) return lengthA.compareTo(lengthB)
                for (offset in 0 until lengthA) {
                    val difference = a[startA + offset].compareTo(b[startB + offset])
                    if (difference != 0) return difference
                }
                if (tieBreak == 0) tieBreak = (startA - i).compareTo(startB - j)
                i = endA
                j = endB
            } else if (charA != charB) {
                return charA.alphabetPlace().compareTo(charB.alphabetPlace())
            } else {
                i++
                j++
            }
        }
        val remaining = (a.length - i).compareTo(b.length - j)
        return when {
            remaining != 0 -> remaining
            tieBreak != 0 -> tieBreak
            else -> a.compareTo(b)
        }
    }

    /** The code of the "0" of this digit's script, whose ten decimal digits are consecutive code points. */
    private fun Char.zero() = this - digitToInt()

    /** Where the run of digits of the script whose "0" is [zero] that starts at [start] ends. */
    private fun String.runEnd(start: Int, zero: Char): Int {
        var end = start
        while (end < length && this[end] in zero..zero + 9) end++
        return end
    }
}
