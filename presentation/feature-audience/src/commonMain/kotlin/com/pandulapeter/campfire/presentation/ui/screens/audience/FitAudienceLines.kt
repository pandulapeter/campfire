/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import kotlin.math.max
import kotlin.math.min

/**
 * Lays the whole song of [page] out in one column of [width], as large as [LEAST_LINES_SHOWN] lines of it fit in [height]
 * at any place of it, or null where there is no room for any text at all. One size for the song: one that changed as the
 * lines go by would move all of them at once.
 *
 * As on a page, a line that is not broken is worth a smaller text, though less of it here, where a line or two is all there
 * is to lose the place in.
 *
 * @param largest The text size no song is set larger than, however short its lines are.
 */
internal inline fun fitAudienceLines(page: MeasuredPage, width: Float, height: Float, largest: Float, breathe: () -> Unit = {}): AudienceLayout? {
    var best: Arrangement? = null
    var size = largest
    while (size >= SMALLEST_SIZE && size > (best?.rating ?: 0f)) {
        arrangeInLines(page, size, width, height)?.let { arrangement -> if (arrangement.rating > (best?.rating ?: 0f)) best = arrangement }
        size *= SIZE_STEP
        breathe()
    }
    return best?.let { layoutOf(page, it) }
}

internal fun arrangeInLines(page: MeasuredPage, size: Float, width: Float, height: Float): Arrangement? {
    val lineLimit = width / size
    val rows = page.sections.flatMap { section -> section.lines.map { it.words.rowCount(lineLimit) ?: return null } }
    if (rows.isEmpty()) return null
    val rating = size * (1f - min(MOST_BROKEN_LINES_COST, BROKEN_LINES_COST * rows.count { it > 1 } / rows.size))
    val arrangement = Arrangement(size = size, rating = rating, lineLimit = lineLimit, columns = listOf(page.units(lineLimit, mayCut = false)))
    val lines = layoutOf(page, arrangement).lineSpansOf(page)
    val isFitting = lines.indices.all { first -> lines[min(first + LEAST_LINES_SHOWN - 1, lines.lastIndex)].bottom - lines[first].top <= height / size }
    return arrangement.takeIf { isFitting }
}

/** Every line of [page], set in this one column, in multiples of the text size. */
internal fun AudienceLayout.lineSpansOf(page: MeasuredPage): List<AudienceLineSpan> {
    val lines = mutableListOf<AudienceLineSpan>()
    var top: Float? = null
    columns.single().rows.forEach { row ->
        val from = top ?: row.top
        val index = row.line
        if (index == null) {
            top = from
            return@forEach
        }
        val bottom = row.top + page.sections[row.section].lines[index].style.height + if (row.hasChords) AudienceChordStyle.HEIGHT else 0f
        val last = lines.lastOrNull()
        if (last != null && last.section == row.section && last.line == index) {
            lines[lines.lastIndex] = AudienceLineSpan(row.section, index, top = last.top, bottom = max(last.bottom, bottom))
        } else {
            lines += AudienceLineSpan(row.section, index, top = from, bottom = bottom)
        }
        top = null
    }
    return lines
}

private const val BROKEN_LINES_COST = 0.2f
private const val MOST_BROKEN_LINES_COST = 0.15f
