/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.chordpro.text.asSingleLine
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FieldTextTest {

    @Test
    fun `a letter past the limit is refused wherever it is typed`() {
        listOf(0, 2, 5).forEach { caret ->
            assertEquals(field("abcde", caret), field("abcde", caret).typing("x", maxLength = 5), "At $caret of the limit.")
            assertEquals(field("abcde", caret), field("abcde", caret).typing("x", maxLength = 3), "At $caret past the limit.")
            assertEquals(caret + 1, field("abcde", caret).typing("x", maxLength = 6).selection.end, "At $caret under the limit.")
        }
        // Beside its like, where the text alone does not say which of the two was typed.
        assertEquals(field("aaa", 1), field("aaa", 1).typing("a", maxLength = 3))
    }

    @Test
    fun `a paste keeps the start of what it brings`() {
        assertEquals(field("abXYcd", 4), field("abcd", 2).typing("XYZ", maxLength = 6))
        assertEquals(field("aXYZe", 4), TextFieldValue("abcde", TextRange(1, 4)).typing("XYZW", maxLength = 3))
        assertEquals(field("abXcd", 3), field("abcd", 2).typing("X\uD83D\uDC69\u200D\uD83D\uDC67", maxLength = 6))
    }

    @Test
    fun `an over-long text is edited down a letter at a time and grows no more`() {
        val erased = field("abcdefgh", 8).changedTo(field("abcdefg", 7), maxLength = 3)
        assertEquals(field("abcdefg", 7), erased)
        assertEquals(erased, erased.typing("x", maxLength = 3))
    }

    @Test
    fun `a word corrected far from the caret takes nothing out of the words after it`() =
        assertEquals("the cat", field("teh cat", 7).changedTo(field("they cat", 8), maxLength = 7).text)

    @Test
    fun `a word still composed is left alone while it fits and composed no more once it is cut`() {
        val composing = TextFieldValue("abcd", TextRange(4), composition = TextRange(2, 4))
        assertSame(composing, field("abc", 3).changedTo(composing, maxLength = 4))
        assertEquals(field("abc", 3), field("abc", 3).changedTo(composing, maxLength = 3))
    }

    @Test
    fun `the caret stays behind what was typed where something of it is not taken`() {
        assertEquals(field("abcd", 2), field("abcd", 2).typing("{", clean = ChordProDirectiveValues::typed))
        assertEquals(field("ab x ycd", 6), field("abcd", 2).typing(" x\ny", clean = String::asSingleLine))
    }

    @Test
    fun `a caret moved in a text the field would not take changes nothing of it`() {
        val moved = field("1969/70", 2)
        assertSame(moved, field("1969/70", 7).changedTo(moved, maxLength = 4, keepsLonger = false) { text -> text.filter(Char::isDigit) })
        assertEquals(field("1969", 4), field("1969/70", 7).changedTo(field("1969/705", 8), maxLength = 4, keepsLonger = false) { text -> text.filter(Char::isDigit) })
    }

    @Test
    fun `a text saved as a plain string by an earlier version is restored`() {
        // Through the untyped saver, as the saved state hands over what it holds.
        @Suppress("UNCHECKED_CAST")
        val saver = FieldTextSaver as Saver<TextFieldValue, Any>
        assertEquals(field("No encore", 0), saver.restore("No encore"))
        assertEquals("No encore", with(saver) { SaverScope { true }.save(field("No encore", 2)) })
    }

    @Test
    fun `whatever is typed over whatever stood there leaves the rest of it as it was`() = repeat(20_000) { seed ->
        val random = Random(seed)
        val before = random.text(12)
        val (from, to) = List(2) { Graphemes.boundaries(before).random(random) }.sorted().let { (from, to) -> if (random.nextBoolean()) from to to else to to to }
        val typed = random.text(8)
        val limit = random.nextInt(16)
        val changed = field(before.replaceRange(from, to, typed), from + typed.length)
        val result = TextFieldValue(before, TextRange(from, to)).changedTo(changed, limit)

        val case = "Seed $seed: '$typed' over $from..$to of '$before', limit $limit, left '${result.text}'"
        val longest = maxOf(limit, before.length)
        assertTrue(result.text.startsWith(before.take(from)) && result.text.endsWith(before.drop(to)), case)
        assertTrue(result.text.length <= longest && result.text.length >= from + before.length - to, case)
        if (changed.text.length <= longest) assertSame(changed, result, case)
        val kept = result.text.substring(from, result.text.length - (before.length - to))
        if (from == to) {
            assertTrue(typed.startsWith(kept), case)
            assertEquals(from + kept.length, result.selection.end, case)
        }
        assertTrue(result.text.indices.none { result.text[it].isHighSurrogate() && result.text.getOrNull(it + 1)?.isLowSurrogate() != true }, "$case: half a letter")
    }

    private fun Random.text(longest: Int) = buildString { repeat(nextInt(longest)) { append(LETTERS.random(this@text)) } }

    private fun field(text: String, caret: Int) = TextFieldValue(text, TextRange(caret))

    private fun TextFieldValue.typing(typed: String, maxLength: Int = Int.MAX_VALUE, clean: (String) -> String = { it }) =
        changedTo(field(text.replaceRange(selection.min, selection.max, typed), selection.min + typed.length), maxLength, clean = clean)

    private companion object {
        /** Few, so that what is typed is often like what stands beside it: plain, with a mark, a mark alone, and in pairs of units. */
        val LETTERS = listOf("a", "b", " ", "\n", "o\u030B", "\u0301", "\uD83D\uDE00", "\uD83D\uDE01", "\uD83D\uDC69\u200D\uD83D\uDC67", "\u05E9\u05C1")
    }
}
