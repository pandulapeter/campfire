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
 */
internal class SectionPairs(
    sectionCount: Int,
    isNarrow: (section: Int) -> Boolean,
    sectionGap: Int,
    maxRowHeight: Int,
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
            val hole = height - min(first, second)
            if (hole > stackedHeight - height) unevenHoles[section] = hole.toInt()
        }
    }

    /** Whether any pair is uneven. */
    val hasUneven = unevenHoles.any { it > 0 }

    /** Whether the pair [section] starts leaves more of its row empty under the shorter of the two than it saves over stacking them. */
    fun isUneven(section: Int) = unevenHoles[section] > 0

    /** How much the pair [section] starts leaves empty under the shorter of the two where it [isUneven], else nothing. */
    fun unevenHoleAt(section: Int) = unevenHoles[section]

    /** How tall the pair [section] starts is, or -1 where it starts none, an uneven one being none unless [setsUnevenPairs]. */
    fun heightAt(section: Int, setsUnevenPairs: Boolean) = if (setsUnevenPairs || !isUneven(section)) heights[section] else -1
}
