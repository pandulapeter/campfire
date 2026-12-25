/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PrintCutDirectionsTest {

    @Test fun `a text that fits a line is left as it is`() =
        assertEquals(listOf("\u2067הטאב מוסתר\u2069"), listOf("\u2067הטאב מוסתר\u2069").readAsCut(WritingDirection.LEFT_TO_RIGHT))

    @Test fun `the room before a word of a run read against the line stays out of the run`() {
        val room = "$PADDING_MARK$PADDING$PADDING"
        assertEquals(listOf("hello ", "${room}world"), listOf("hello ", "${room}world").readAsCutInPlace(WritingDirection.RIGHT_TO_LEFT))
        assertEquals(listOf("hello", "$room\u200E(world"), listOf("hello ", "$room(world").readAsCutInPlace(WritingDirection.RIGHT_TO_LEFT))
    }

    @Test fun `every piece of an isolated text is isolated`() = assertEquals(
        listOf("\u2067מוצג כפי \u2069", "\u2067שנכתב: אי \u2069", "\u2067אפשר\u2069"),
        listOf("\u2067מוצג כפי ", "שנכתב: אי ", "אפשר\u2069").readAsCut(WritingDirection.LEFT_TO_RIGHT),
    )

    @Test fun `an isolate that is closed in a piece is not opened again in the next`() = assertEquals(
        listOf("\u2067\u2066A\u2069 מינור \u2069", "\u2067טבעי\u2069 x"),
        listOf("\u2067\u2066A\u2069 מינור ", "טבעי\u2069 x").readAsCut(WritingDirection.LEFT_TO_RIGHT),
    )

    @Test fun `a first-strong isolate goes on in the direction its text started in`() = assertEquals(
        listOf("1. \u2068שיר על \u2069", "\u2067Paris\u2069"),
        listOf("1. \u2068שיר על ", "Paris\u2069").readAsCut(WritingDirection.LEFT_TO_RIGHT),
    )

    @Test fun `punctuation at a cut stays in a run read against the line`() {
        assertEquals(listOf("hello,\u200E ", "world"), listOf("hello, ", "world").readAsCut(WritingDirection.RIGHT_TO_LEFT))
        assertEquals(listOf("hello ", "\u200E(world) x"), listOf("hello ", "(world) x").readAsCut(WritingDirection.RIGHT_TO_LEFT))
        assertEquals(listOf("שלום,\u200F ", "עולם"), listOf("שלום, ", "עולם").readAsCut(WritingDirection.LEFT_TO_RIGHT))
    }

    @Test fun `a number at a cut stays in a run read against the line`() {
        assertEquals(listOf("hello ", "\u200E12 world"), listOf("hello ", "12 world").readAsCut(WritingDirection.RIGHT_TO_LEFT))
        assertEquals(listOf("שלום ", "\u200F12 עולם"), listOf("שלום ", "12 עולם").readAsCut(WritingDirection.LEFT_TO_RIGHT))
    }

    @Test fun `punctuation at a cut between two runs or in one read with the line needs no mark`() {
        assertEquals(listOf("hello, ", "עולם"), listOf("hello, ", "עולם").readAsCut(WritingDirection.RIGHT_TO_LEFT))
        assertEquals(listOf("hello, ", "world"), listOf("hello, ", "world").readAsCut(WritingDirection.LEFT_TO_RIGHT))
    }

    @Test fun `a line pointed into takes its marks in the place of the space it is cut at`() {
        val rightToLeft = WritingDirection.RIGHT_TO_LEFT
        assertEquals(listOf("hello,\u200E", "world"), listOf("hello, ", "world").readAsCutInPlace(rightToLeft))
        assertEquals(listOf("hello,\u200E ", "world"), listOf("hello,  ", "world").readAsCutInPlace(rightToLeft))
        assertEquals(listOf("hello,\u200E", "world"), listOf("hello,\u200B", "world").readAsCutInPlace(rightToLeft))
        assertEquals(listOf("hello", "\u200E(world)"), listOf("hello ", "(world)").readAsCutInPlace(rightToLeft))
        assertEquals(listOf("hello", "\u200E12 world"), listOf("hello ", "12 world").readAsCutInPlace(rightToLeft))
        listOf(listOf("hello ", "world"), listOf("hello, ", "עולם"), listOf("שלום, ", "עולם"), listOf("hello,", "world"), listOf("hello,\u00A0", "world")).forEach {
            assertEquals(it, it.readAsCutInPlace(rightToLeft))
        }
    }

    @Test fun `a later piece of a text of no direction reads as its first letter says`() {
        assertEquals(listOf("שלום ", "\u200FParis שלום"), listOf("שלום ", "Paris שלום").readAsCut(null))
        assertEquals(listOf("hello ", "\u200Eשלום"), listOf("hello ", "שלום").readAsCut(null))
        assertEquals(listOf("hello ", "world"), listOf("hello ", "world").readAsCut(null))
    }
}
