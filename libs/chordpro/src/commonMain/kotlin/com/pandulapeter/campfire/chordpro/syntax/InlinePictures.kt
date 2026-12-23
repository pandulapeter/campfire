/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ImageAlignment
import com.pandulapeter.campfire.chordpro.model.InlineLength
import com.pandulapeter.campfire.chordpro.model.InlinePicture

/** The `<img>` tags of a line of lyrics, for [ChordProMarkup]. */
internal object InlinePictures {

    /**
     * The picture an `<img>` with [attributes] draws at [position], or null for one naming neither a file nor an id (a
     * chord's diagram, `chord=`, is not drawn). A value that cannot be read is left out.
     */
    fun read(attributes: MarkupAttributes.Read, position: Int): InlinePicture? {
        fun value(name: String) = attributes.valueOf(name)?.trim()?.takeIf { it.isNotEmpty() }
        val id = value(ChordProImageDirectives.ID)
        val src = value(ChordProImageDirectives.SRC)
        if (id == null && src == null) return null
        val (scaleX, scaleY) = value("scale")?.let(::scales) ?: (1.0 to 1.0)
        return InlinePicture(
            position = position,
            id = id,
            src = src,
            width = value("width")?.let(::length)?.takeIf { it.isAboveZero },
            height = value("height")?.let(::length)?.takeIf { it.isAboveZero },
            scaleX = scaleX,
            scaleY = scaleY,
            dx = value("dx")?.let(::length),
            dy = value("dy")?.let(::length),
            advance = value("w")?.let(::length),
            lineHeight = value("h")?.let(::length),
            alignment = value("align")?.lowercase()?.let { written -> ImageAlignment.entries.firstOrNull { it.name.lowercase() == written } },
        )
    }

    /**
     * The pictures of a line read as [stripped], each told whether some of its [chords], still placed as written and in
     * order, come after it.
     */
    fun placed(stripped: ChordProMarkup.Stripped, chords: List<ChordProLine.Lyrics.Chord>): List<InlinePicture> = stripped.pictures.map { (tag, picture) ->
        // The first chord after it is the nearest, and a line may hold thousands of both.
        val next = chords.getOrNull(-chords.binarySearch { if (it.position > tag) 1 else -1 } - 1)
        picture.copy(isBeforeChords = next != null && stripped.offsetOf(next.position) == picture.position)
    }

    /** `2` or `50%` for both directions, or two of them apart by a comma for across and up; null for anything else. */
    fun scales(written: String): Pair<Double, Double>? {
        val factors = written.split(',').map { factor ->
            val trimmed = factor.trim()
            number(trimmed.removeSuffix("%"))?.takeIf { it > 0 }?.let { if (trimmed.endsWith('%')) it / 100 else it } ?: return null
        }
        return if (factors.size > 2) null else factors.first() to factors.last()
    }

    private fun length(written: String): InlineLength? {
        val value = written.lowercase()
        return when {
            value.endsWith("em") -> number(value.dropLast(2))?.let(InlineLength::Ems)
            value.endsWith("ex") -> number(value.dropLast(2))?.let { InlineLength.Ems(it / 2) }
            else -> number(value.removeSuffix("pt").removeSuffix("px"))?.let(InlineLength::Points)
        }
    }

    private val InlineLength.isAboveZero get() = when (this) {
        is InlineLength.Points -> points > 0
        is InlineLength.Ems -> ems > 0
    }

    /** A number in digits with at most one sign and decimal point; not `toDoubleOrNull` alone, which reads `NaN` and `1f` too. */
    private fun number(written: String): Double? {
        val digits = written.trim().removePrefix("-")
        if (digits.none { it in '0'..'9' } || digits.any { it != '.' && it !in '0'..'9' }) return null
        return written.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
    }
}
