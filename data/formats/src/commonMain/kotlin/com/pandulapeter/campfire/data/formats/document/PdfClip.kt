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

import com.pandulapeter.campfire.chordpro.convert.ChordSheet
import com.pandulapeter.campfire.data.formats.document.PdfContentInterpreter.Point
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned

/** The rectangle of the page, as it is read, that what is drawn may be seen in. */
internal data class PdfClip(val left: Double, val top: Double, val right: Double, val bottom: Double) {

    fun within(other: PdfClip) = PdfClip(maxOf(left, other.left), maxOf(top, other.top), minOf(right, other.right), minOf(bottom, other.bottom))

    private val isFinite get() = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite()

    private fun shows(span: ChordSheet.Span, y: Double) = span.end > left && span.start < right && y + span.size * DESCENT > top && y - span.size * ASCENT < bottom

    /** The outline a content draws until it paints it, or makes it the clip of what follows, as the box around it: at least as much shows as in the outline. */
    class Outline {
        private var box: PdfClip? = null

        /** Whether the outline is to be the clip once it is painted. */
        var isClip = false

        fun add(point: Point) {
            box = box?.let { PdfClip(minOf(it.left, point.x), minOf(it.top, point.y), maxOf(it.right, point.x), maxOf(it.bottom, point.y)) } ?: PdfClip(point.x, point.y, point.x, point.y)
        }

        /** The clip once the outline is painted in [clip], and the next one is begun. */
        fun paintedIn(clip: PdfClip): PdfClip {
            val drawn = box?.takeIf { isClip && it.isFinite }
            box = null
            isClip = false
            return if (drawn == null) clip else clip.within(drawn)
        }
    }

    companion object {
        /** The box around the two corners of [box] as [point] places them, or null where it is none. */
        fun of(box: List<Double>, point: (Point) -> Point): PdfClip? {
            if (box.size != 4 || box.any { !it.isFinite() } || box[0] == box[2] || box[1] == box[3]) return null
            val corners = listOf(box[0], box[2]).flatMap { x -> listOf(box[1], box[3]).map { y -> point(Point(x, y)) } }
            return PdfClip(corners.minOf { it.x }, corners.minOf { it.y }, corners.maxOf { it.x }, corners.maxOf { it.y }).takeIf { it.isFinite }
        }

        /**
         * The [glyphs], in the order they were drawn, that a reader sees some of: one outside its clip, the page's own box
         * or one that a page set into another is cut out by, is an earlier edition's or another page's. Text the edge only
         * cuts into, as a title set over two facing pages, is kept whole.
         */
        fun visible(glyphs: List<Positioned>): List<Positioned> {
            val isSeen = BooleanArray(glyphs.size) { index -> glyphs[index].let { glyph -> glyph.clip?.shows(glyph.span, glyph.y) != false } }
            fun carry(from: Int, to: Int) {
                val seen = glyphs[from]
                val next = glyphs[to]
                if (!isSeen[from] || seen.y != next.y || seen.clip != next.clip) return
                if (maxOf(seen.span.start, next.span.start) - minOf(seen.span.end, next.span.end) <= seen.span.size) isSeen[to] = true
            }
            for (index in 1..glyphs.lastIndex) carry(index - 1, index)
            for (index in glyphs.lastIndex downTo 1) carry(index, index - 1)
            return glyphs.filterIndexed { index, _ -> isSeen[index] }
        }

        /** How far letters reach over and under their baseline, as shares of their size. */
        private const val ASCENT = 0.75
        private const val DESCENT = 0.25
    }
}
