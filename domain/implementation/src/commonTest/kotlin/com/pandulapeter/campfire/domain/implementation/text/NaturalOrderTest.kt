/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.text

import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.testing.HardName
import kotlin.math.sign
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NaturalOrderTest {

    private val normalizeText = NormalizeTextUseCaseImpl()

    @Test
    fun `numbers in a text compare by their value`() {
        assertOrdered("ohio 2", "ohio 10")
        assertOrdered("psalm 9", "psalm 23")
        assertOrdered("long 200", "long 1000")
        assertOrdered("2pac", "10cc")
        assertOrdered("a1b2", "a1b10")
    }

    @Test
    fun `numbers of one value are told apart by their leading zeros only once the rest ties`() {
        assertOrdered("7", "007")
        assertOrdered("007", "8")
        assertOrdered("track 007", "track 7b")
    }

    @Test
    fun `a text that ends first comes first and only equal texts tie`() {
        assertOrdered("a", "a1")
        assertOrdered("", "a")
        assertEquals(0, NaturalOrder.compare("abc", "abc"))
    }

    @Test
    fun `a run longer than any number type still compares by value`() {
        assertOrdered("9".repeat(40), "1" + "0".repeat(40))
    }

    @Test
    fun `other scripts’ digits compare by value among themselves and as characters against another script’s`() {
        assertOrdered("آهنگ ۲", "آهنگ ۱۰")
        assertOrdered("ohio ２", "ohio １０")
        assertOrdered("ohio 10", "ohio ２")
        assertOrdered("2", "２")
    }

    @Test
    fun `the order has no cycle across scripts`() {
        val texts = listOf("10", "９", "a", "9", "１０", "۲", "۱۰", "b2", "b10", "007", "7", "", "ك", "ک", "گ", "ه", "و", "і", "и", "й") + HardName.entries.map { it.text.lowercase() }
        texts.forEach { x ->
            texts.forEach { y ->
                assertEquals(-NaturalOrder.compare(y, x).sign, NaturalOrder.compare(x, y).sign, "\"$x\" against \"$y\"")
                texts.forEach { z ->
                    if (NaturalOrder.compare(x, y) <= 0 && NaturalOrder.compare(y, z) <= 0) {
                        assertTrue(NaturalOrder.compare(x, z) <= 0, "\"$x\" ≤ \"$y\" ≤ \"$z\" but not \"$x\" ≤ \"$z\"")
                    }
                }
            }
        }
        assertEquals(texts.shuffled(Random(1)).sortedWith(NaturalOrder), texts.shuffled(Random(2)).sortedWith(NaturalOrder))
    }

    @Test
    fun `folded Hungarian and Hebrew titles keep their letters’ order with numbers by value`() {
        assertOrdered(normalizeText("Ő 2"), normalizeText("Ő 10"))
        assertOrdered(normalizeText("Őt"), normalizeText("Oz"))
        assertOrdered("שיר 2", "שיר 10")
        assertOrdered("אבא", "בית")
    }

    @Test
    fun `Persian and Ukrainian letters stand where their alphabets have them`() {
        listOf("ابپتجچحزژسقکگلموهی", "абвгґдеєжзиіїйклмнюя", "АБВГҐДЕЄЖЗИІЇЙКЛМНЮЯ", "деёжз").forEach { alphabet ->
            val letters = alphabet.map { it.toString() }
            assertEquals(letters, letters.shuffled(Random(1)).sortedWith(NaturalOrder))
        }
        assertOrdered("پرتغالی", "ترکی")
        assertOrdered("і знову", "київ")
    }

    @Test
    fun `texts without digits compare as plain text`() {
        val random = Random(1)
        val texts = List(200) { CharArray(random.nextInt(9)) { LETTERS[random.nextInt(LETTERS.length)] }.concatToString() }
        texts.zipWithNext().forEach { (x, y) ->
            assertEquals(x.compareTo(y).sign, NaturalOrder.compare(x, y).sign, "\"$x\" against \"$y\"")
        }
    }

    private fun assertOrdered(first: String, second: String) {
        assertTrue(NaturalOrder.compare(first, second) < 0, "\"$first\" does not come before \"$second\".")
        assertTrue(NaturalOrder.compare(second, first) > 0, "\"$second\" does not come after \"$first\".")
    }
}

private const val LETTERS = "ab é-_ő"
