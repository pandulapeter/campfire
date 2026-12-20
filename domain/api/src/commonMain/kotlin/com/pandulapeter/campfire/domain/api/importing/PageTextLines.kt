/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.api.importing

import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.pageSong.PageLine
import com.pandulapeter.campfire.pageSong.textLinesOf
import com.pandulapeter.campfire.pageSong.PageLineMarks as PageModelLineMarks

/**
 * A page's [text] as the lines [PageCropper.songLinesOf] reads, split as the converter splits it (`textLinesOf`), each
 * with its [marks] only where the page read counted the same lines: one mark for each line of the text split at `\n`. A
 * line the converter parts further, at a lone `\r` or a soft line break, gives its marks to each printed part, only the
 * first of them starting a new block: one such break must not cost a whole page its marks.
 * Anything else (a paste, which has none, or a text changed on its way, a source link taken off its end) is read from
 * the text alone, which the model was trained on too; a mark never lands on another line than its own.
 */
fun pageTextLinesOf(text: String, marks: List<PageLineMarks?>?): List<PageLine> {
    val readLines = text.split('\n')
    if (marks == null || marks.size != readLines.size) return textLinesOf(text).map { PageLine(text = it) }
    return readLines.flatMapIndexed { index, readLine ->
        // The \r of a \r\n ends its line with the \n rather than parting it.
        val parts = textLinesOf(if (index < readLines.lastIndex) readLine.removeSuffix("\r") else readLine)
        val lineMarks = marks[index]?.toPageModelLineMarks()
        val firstPrinted = parts.indexOfFirst { it.isNotBlank() }
        parts.mapIndexed { part, line ->
            val partMarks = when {
                parts.size == 1 || part == firstPrinted -> lineMarks
                line.isBlank() -> null
                else -> lineMarks?.copy(isNewBlock = false)
            }
            PageLine(text = line, marks = partMarks)
        }
    }
}

private fun PageLineMarks.toPageModelLineMarks() = PageModelLineMarks(
    size = size,
    isBold = isBold,
    isItalic = isItalic,
    isMonospace = isMonospace,
    isHeading = isHeading,
    isLink = isLink,
    isNewBlock = isNewBlock,
    isLandmark = isLandmark,
)
