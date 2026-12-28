/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.model.SectionType
import kotlin.math.abs

/**
 * How well a grid a lyric section's chords match suits that section, the better the lesser: first one of the
 * section's name (its label, else its kind, compared as a hidden grid's label binds a section), then one whose name is the
 * same but for a number (`Chorus 2`); then one playing the section's chords whole ([MatchingGrid.isWhole]), and of those
 * alone the one whose bars are nearest in number to what the section's lines take at the song's own pace.
 */
internal data class GridFit(private val nameRank: Int, private val isPartial: Boolean, private val barsApart: Double) : Comparable<GridFit> {

    override fun compareTo(other: GridFit) = compareValuesBy(this, other, { it.nameRank }, { it.isPartial }, { it.barsApart })

    companion object {

        /**
         * The fit of a grid named [gridName] playing [bars] bars, its chords whole or not ([isWhole]), to a section of [type] labelled [label] of [lines] lines,
         * [barsPerLine] being the song's pace ([paceOf]): where it has none, no length suits better than another.
         */
        fun of(gridName: String?, bars: Int, isWhole: Boolean, type: SectionType, label: String?, lines: Int, barsPerLine: Double?): GridFit {
            val name = gridName?.let(SungOverDirectives::labelKeyOf).orEmpty()
            val sectionName = (label ?: ChordProPlays.kindNameOf(type))?.let(SungOverDirectives::labelKeyOf).orEmpty()
            // A number is written after the name or, in some languages, before it ("2. versszak").
            val letters = name.filter { it.isLetter() }
            val nameRank = when {
                name.isNotEmpty() && name == sectionName -> 0
                letters.isNotEmpty() && letters == sectionName.filter { it.isLetter() } -> 1
                else -> 2
            }
            return GridFit(nameRank, isPartial = !isWhole, barsApart = if (barsPerLine == null || !isWhole) 0.0 else abs(bars - lines * barsPerLine))
        }

        /**
         * The bars a line of the song takes, from those each section sung over a grid takes ([barsPerLine]): the median, so
         * that one among several put on the wrong grid does not set it, the lesser of two; null where there is none.
         */
        fun paceOf(barsPerLine: List<Double>): Double? = barsPerLine.sorted().let { it.getOrNull((it.size - 1) / 2) }
    }
}
