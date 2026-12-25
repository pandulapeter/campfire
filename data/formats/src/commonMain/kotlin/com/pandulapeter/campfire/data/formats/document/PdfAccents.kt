/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
import kotlin.math.abs

/**
 * Accents drawn apart from their letters. A font of bare letters (TeX's own among them) has no accented ones, so a page set
 * in it draws the accent, moves back, and draws the letter under it, or the other way round for a cedilla; read one after
 * the other they are two characters, and a dotless i no letter of any word.
 */
internal object PdfAccents {

    /** [glyphs], in the order they were drawn, with each accent drawn over the letter next to it made one with it. */
    fun composed(glyphs: List<Positioned>): List<Positioned> {
        if (glyphs.none { it.span.text in ACCENTS }) return glyphs
        val result = mutableListOf<Positioned>()
        var index = 0
        while (index < glyphs.size) {
            val glyph = glyphs[index++]
            val accent = ACCENTS[glyph.span.text]
            val next = if (accent == null) null else glyphs.getOrNull(index)?.let { composed(it, glyph, accent) }
            val previous = if (accent == null || next != null) null else result.lastOrNull()?.let { composed(it, glyph, accent) }
            when {
                next != null -> { result += next; index++ }
                previous != null -> result[result.lastIndex] = previous
                else -> result += glyph
            }
        }
        return result
    }

    /** [letter] with the [accent] drawn as [mark], or null where that is not over it or the two make no letter. */
    private fun composed(letter: Positioned, mark: Positioned, accent: String): Positioned? {
        val span = letter.span
        // A capital's accent is raised by as much as the capital is taller than a small letter.
        if (span.text.length != 1 || span.pieces.isNotEmpty() || abs(mark.y - letter.y) > span.size * MAX_RAISE) return null
        if (abs(mark.span.size - span.size) > span.size * SIZE_ROUNDING || (mark.span.start + mark.span.end) / 2 !in span.start..span.end) return null
        val name = when (span.text) {
            "\u0131" -> "i"
            "\u0237" -> "j"
            else -> span.text
        }
        return pdfGlyphNames[name + accent]?.let { letter.copy(span = span.copy(text = it)) }
    }

    /** The accents a font holds as glyphs of their own, by what the glyph names of accented letters call them. */
    private val ACCENTS = mapOf(
        "`" to "grave",
        "\u00b4" to "acute",
        "\u02c6" to "circumflex",
        "\u02dc" to "tilde",
        "\u00a8" to "dieresis",
        "\u02c7" to "caron",
        "\u02d8" to "breve",
        "\u00af" to "macron",
        "\u02d9" to "dotaccent",
        "\u02da" to "ring",
        "\u02dd" to "hungarumlaut",
        "\u00b8" to "cedilla",
        "\u02db" to "ogonek",
    )

    /** How far, in ems, an accent's baseline may lie from its letter's. */
    private const val MAX_RAISE = 0.35

    /** How far apart, as a share of the letter's, the two sizes may be. */
    private const val SIZE_ROUNDING = 0.1
}
