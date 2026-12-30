/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.grid

import kotlin.math.max
import kotlin.math.min

/**
 * Which of [sectionCount] sections may be set side by side with the one after them: both [isNarrow], in a row no taller
 * than [maxRowHeight], [sectionHeight] being a section's height in a row of a number of columns.
 *
 * Whether a pair is uneven is judged with the [hiddenHeight] a section has folded away added to it, so that folding one
 * of the two, or unfolding it, leaves the pair as it was: the header just pressed would go to the other side of the page
 * otherwise, away from the pointer that is about to press it again.
 */
internal class SectionPairs(
    sectionCount: Int,
    isNarrow: (section: Int) -> Boolean,
    sectionGap: Int,
    maxRowHeight: Int,
    hiddenHeight: (section: Int) -> Int,
    sectionHeight: (section: Int, columnCount: Int) -> Long,
) {
    private val heights = LongArray(sectionCount) { -1 }
    private val unevenHoles = IntArray(sectionCount)

    init {
        for (section in 0 until sectionCount - 1) {
            if (!isNarrow(section) || !isNarrow(section + 1)) continue
            val first = sectionHeight(section, 2)
            val second = sectionHeight(section + 1, 2)
            val height = max(first, second)
            val stackedHeight = sectionHeight(section, 1) + sectionGap + sectionHeight(section + 1, 1)
            if (height >= stackedHeight || height > maxRowHeight) continue
            heights[section] = height
            val unfoldedFirst = first + hiddenHeight(section)
            val unfoldedSecond = second + hiddenHeight(section + 1)
            val shorter = min(unfoldedFirst, unfoldedSecond)
            val hole = max(unfoldedFirst, unfoldedSecond) - shorter
            if (hole > UNEVEN_HOLE_SHARE * shorter + sectionGap) unevenHoles[section] = hole.toInt()
        }
    }

    /** Whether any pair is uneven. */
    val hasUneven = unevenHoles.any { it > 0 }

    /** Whether the pair [section] starts leaves far more of its row empty under the shorter of the two than it saves over stacking them, both unfolded. */
    fun isUneven(section: Int) = unevenHoles[section] > 0

    /** How much the pair [section] starts leaves empty under the shorter of the two, both unfolded, where it [isUneven], else nothing. */
    fun unevenHoleAt(section: Int) = unevenHoles[section]

    /** How tall the pair [section] starts is, or -1 where it starts none, an uneven one being none unless [setsUnevenPairs]. */
    fun heightAt(section: Int, setsUnevenPairs: Boolean) = if (setsUnevenPairs || !isUneven(section)) heights[section] else -1
}

/**
 * How many times over the shorter of a pair must fit the hole under it for the pair to be uneven. Stacking two sections
 * moves the hole beside them instead, so a pair closer than this is no better for it.
 */
private const val UNEVEN_HOLE_SHARE = 2
