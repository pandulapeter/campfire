/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.pageSong

import kotlin.math.exp

/**
 * Finds the song on a page: labels each line with the page model (`tools/page-model`) and crops the page to the song and
 * its details, keeping every line the model is not sure is clutter. It never changes a line's text: it only answers which
 * lines to keep, so what the caller converts is the page's own lines.
 *
 * Built once from the weights `tools/page-model/export.py` writes, which the caller reads from wherever it ships them. A
 * weights file holds several models trained alike from different seeds, and a line's scores are the mean of their
 * probabilities: one model's mistakes are mostly its own, so the mean loses far fewer of the song's lines at the same
 * threshold. [crop] holds no state between calls and may be called from several threads at once. The work grows with the
 * lines' characters and the models' count (about a tenth of a second a model for a page of three hundred lines on a
 * desktop, so two for a file of two), so call it off the main thread, or, where there is no other, with a pause that gives
 * way to its other work.
 *
 * @param weights the weights file's bytes, parsed once here.
 * @throws IllegalArgumentException when [weights] is not a page model's weights of the version this library reads, names
 * no model or too many, or is cut short or too long for the shapes it names.
 */
public class PageSong(
    weights: ByteArray,
) {
    private val models = PageModelWeights.of(weights).map(::PageModel)

    /**
     * Labels the first [MAX_LINES] of [lines] and crops them; lines past that are kept only in a crop holding no song, which
     * keeps every line, as a song is rarely that far down a page, and a crop leaving printed ones out says so
     * ([PageCrop.isCut]). An empty list answers a crop holding no song.
     *
     * [pause] is called every few milliseconds of the work, and may suspend or throw. Where it suspends, a browser also runs
     * the rest of a long pass in its optimized code, which it only ever enters anew.
     */
    public suspend fun crop(lines: List<PageLine>, source: PageLineSource, pause: suspend () -> Unit = {}): PageCrop {
        val read = lines.take(MAX_LINES)
        val isUnreadPrinted = (MAX_LINES until lines.size).any { index -> !lines[index].text.all { isSpace(it.code) } }
        return cropOf(
            scores = scoresOf(logitsOf(read, source, pause)),
            lineCount = lines.size,
            blankLines = blankLinesOf(read),
            staffLines = staffLinesOf(read.map { it.text }),
            isUnreadPrinted = isUnreadPrinted,
        )
    }

    /** Each model's logits for each line, in the weights file's order. */
    internal suspend fun logitsOf(lines: List<PageLine>, source: PageLineSource, pause: suspend () -> Unit = {}) = models.map { it.logitsOf(lines, source, pause) }

    /**
     * The lines the gate does not score: those `strip()` empties, every character Python's `isspace` (read on the raw
     * text, so a line of only format characters, which the model sees as empty, is still printed to the gate).
     */
    internal fun blankLinesOf(lines: List<PageLine>): Set<Int> =
        lines.indices.filterTo(mutableSetOf()) { index -> lines[index].text.all { isSpace(it.code) } }

    /** Each line's probabilities, the mean of the models' softmax as `gate.py` averages them. */
    private fun scoresOf(logitsByModel: List<List<FloatArray>>) = List(logitsByModel.first().size) { line ->
        val sum = FloatArray(PageLineLabel.entries.size)
        for (logits in logitsByModel) {
            val row = logits[line]
            val largest = row.max()
            val exponents = FloatArray(row.size) { exp(row[it] - largest) }
            val total = exponents.sum()
            for (label in sum.indices) sum[label] += exponents[label] / total
        }
        PageLineScores(FloatArray(sum.size) { sum[it] / logitsByModel.size })
    }

    public companion object {

        /**
         * How many of a page's lines are read; the rest are kept only where the model sees no song in these, and the crop
         * says so ([PageCrop.isCut]).
         */
        public const val MAX_LINES: Int = 1500
    }
}
