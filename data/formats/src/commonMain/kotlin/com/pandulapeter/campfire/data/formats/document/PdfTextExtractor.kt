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
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.SheetMusicException
import com.pandulapeter.campfire.data.formats.document.PdfContentInterpreter.Point
import com.pandulapeter.campfire.data.formats.document.PdfContentInterpreter.State
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Line
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.buildLines
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.rows
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.firstPageNumber
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.hasLiftedFooter
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.isEdge
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.isPageCount
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.liftedFooter
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.lowestLine
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.onBaselineOf
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.pageNumber
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.runKey
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.runningLines
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.signature
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.stretches
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.yield
import kotlin.math.abs

/** Text-only PDF interpreter. Images and paths are never opened, an embedded font program only for its encoding. */
object PdfTextExtractor {
    /**
     * Every glyph that is kept becomes a span of its own until the lines are built, so this is what bounds the memory
     * a document can take, and it is set well above a songbook of several hundred songs: anything beyond it is
     * reported as unreadable, which a real songbook must not be.
     */
    internal const val MAX_GLYPHS = 1_000_000

    /** The glyphs shown at all, readable or not, which bounds the time a document can take. */
    internal const val MAX_SHOWN_GLYPHS = 2 * MAX_GLYPHS
    /**
     * The content interpreted and the stream input read in one document, re-reading included. Every distinct stream fits
     * in the decoded cap of [ImportLimits.MAX_IMPORT_SIZE], so this leaves about three times that for header and footer
     * forms and for contents shared between pages before the document is taken for a hostile one.
     */
    internal const val MAX_INTERPRETED_BYTES = 4L * ImportLimits.MAX_IMPORT_SIZE
    /**
     * [edges] are the lines of the page's top and bottom margins laid out across the whole width, as a header or a footer
     * is printed: a page short of text can be read as columns, which would cut a running line into parts that no other
     * page's running line matches.
     */
    internal data class Page(val lines: List<Line>, val height: Double, val edges: List<Line> = emptyList(), val pictureRows: Int = 0)

    /** Throws a [SheetMusicException] for engraved music, whose letters are fewer than its notes: a song's words outnumber them. */
    suspend fun extract(bytes: ByteArray): ChordSheet {
        val file = PdfFile(bytes)
        val pages = mutableListOf<Page>()
        val fonts = mutableMapOf<PdfDictionary, PdfFont>()
        val failedFonts = mutableSetOf<PdfDictionary>()
        val visited = mutableSetOf<PdfValue>()
        val budget = PdfContentBudget()
        var failedPages = 0

        // A malformed font costs the text shown in it, which counts as unreadable, and is not built again on every Tf.
        fun font(dictionary: PdfDictionary): PdfFont? {
            if (dictionary in failedFonts) return null
            fonts[dictionary]?.let { return it }
            return try {
                PdfFont(file, dictionary).also { fonts[dictionary] = it }
            } catch (exception: PdfLimitException) {
                throw exception
            } catch (exception: Exception) {
                if (file.isEncrypted) throw exception
                failedFonts += dictionary
                null
            }
        }

        /**
         * The [glyphs] a reader sees: text drawn past the corners of the page ([from], [to]) or of its [crop] box, which a box
         * that is none or lies off the page is ignored for, is an earlier edition's or another page's. Text the edge only cuts
         * into, as a title set over two facing pages, is kept whole.
         */
        fun visible(glyphs: List<PdfLineLayout.Positioned>, crop: List<PdfValue>, from: Point, to: Point, point: (Point) -> Point): List<PdfLineLayout.Positioned> {
            var xs = minOf(from.x, to.x)..maxOf(from.x, to.x)
            var ys = minOf(from.y, to.y)..maxOf(from.y, to.y)
            val bounds = crop.map { file.number(it) }
            if (bounds.size == 4 && bounds.all { it.isFinite() }) {
                val corners = listOf(point(Point(bounds[0], bounds[1])), point(Point(bounds[2], bounds[3])))
                val cropXs = maxOf(xs.start, corners.minOf { it.x })..minOf(xs.endInclusive, corners.maxOf { it.x })
                val cropYs = maxOf(ys.start, corners.minOf { it.y })..minOf(ys.endInclusive, corners.maxOf { it.y })
                if (!cropXs.isEmpty() && !cropYs.isEmpty()) {
                    xs = cropXs
                    ys = cropYs
                }
            }
            fun isSeen(glyph: PdfLineLayout.Positioned) = glyph.span.end > xs.start && glyph.span.start < xs.endInclusive && glyph.y > ys.start && glyph.y - glyph.span.size < ys.endInclusive
            val isSeen = BooleanArray(glyphs.size) { isSeen(glyphs[it]) }
            if (isSeen.all { it }) return glyphs
            for (row in glyphs.indices.groupBy { glyphs[it].y }.values) {
                val sorted = row.sortedBy { glyphs[it].span.start }
                fun carry(from: Int, to: Int) {
                    val gap = maxOf(glyphs[from].span.start, glyphs[to].span.start) - minOf(glyphs[from].span.end, glyphs[to].span.end)
                    if (isSeen[from] && gap <= glyphs[from].span.size) isSeen[to] = true
                }
                for (at in 1..sorted.lastIndex) carry(sorted[at - 1], sorted[at])
                for (at in sorted.lastIndex downTo 1) carry(sorted[at], sorted[at - 1])
            }
            return glyphs.filterIndexed { index, _ -> isSeen[index] }
        }

        suspend fun readPage(dictionary: PdfDictionary, resources: PdfDictionary?, box: List<PdfValue>, crop: List<PdfValue>, rotation: Int): Page {
            val bounds = box.map { file.number(it) }
            require(bounds.size == 4 && bounds.all { it.isFinite() && abs(it) < 1_000_000 })
            // A producer that writes 359 means upright, so a rotation that is no multiple of 90 is read as the nearest one.
            val rotate = (((rotation % 360) + 360) % 360 + 45) / 90 * 90 % 360
            // A rectangle may name any two opposite corners, in either order.
            val x0 = minOf(bounds[0], bounds[2]); val y0 = minOf(bounds[1], bounds[3])
            val x1 = maxOf(bounds[0], bounds[2]); val y1 = maxOf(bounds[1], bounds[3])
            require(x1 > x0 && y1 > y0)
            fun point(point: Point) = when (rotate) {
                90 -> Point(point.y - y0, point.x - x0)
                180 -> Point(x1 - point.x, point.y - y0)
                270 -> Point(y1 - point.y, x1 - point.x)
                else -> Point(point.x - x0, y1 - point.y)
            }
            val interpreter = PdfContentInterpreter(file = file, budget = budget, font = ::font, point = ::point)
            val contents = file.resolve(dictionary["Contents"])
            val streams = if (contents is PdfArray) contents.values.mapNotNull(file::stream) else listOfNotNull(file.stream(contents))
            val length = streams.sumOf { it.size.toLong() + 1 }
            requireWithinLimit(length <= ImportLimits.MAX_IMPORT_SIZE) { "PDF page content limit" }
            budget.chargeWork(length)
            val data = ByteArray(length.toInt())
            var at = 0
            for (stream in streams) { stream.copyInto(data, at); at += stream.size; data[at++] = 10 }
            interpreter.interpret(data, resources, State())
            val height = if (rotate in listOf(90, 270)) x1 - x0 else y1 - y0
            val printed = visible(interpreter.glyphs, crop, point(Point(x0, y0)), point(Point(x1, y1)), ::point)
            val glyphs = PdfChordDiagrams.withoutDiagrams(PdfAccents.composed(printed))
            val edges = rows(glyphs.filter { isEdge(it.y, height) }, budget::chargeText)
            val pictureRows = PdfPictureRows.textlessRows(interpreter.pictures, interpreter.glyphs.map { it.y }, height)
            return Page(buildLines(glyphs, height, budget::chargeText), height, edges, pictureRows)
        }

        // A malformed page costs only itself: its slot stays, empty, so that page numbers and the running lines still
        // count it, and it counts as unreadable, so that a document of one bad page is still unreadable as a whole.
        // Budgets and encryption are the document's, and the next page would only run into them again.
        suspend fun page(dictionary: PdfDictionary, resources: PdfDictionary?, box: List<PdfValue>, crop: List<PdfValue>, rotation: Int) {
            // A songbook whose tail is silently left out is worse than one that is reported as unreadable.
            requireWithinLimit(pages.size < 2000) { "PDF page limit" }
            pages += try {
                readPage(dictionary, resources, box, crop, rotation)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: PdfLimitException) {
                throw exception
            } catch (exception: Exception) {
                if (file.isEncrypted) throw exception
                budget.shown++; budget.unreadable++; failedPages++
                Page(emptyList(), 792.0)
            }
            yield()
        }

        suspend fun walk(value: PdfValue?, inheritedResources: PdfDictionary?, inheritedBox: List<PdfValue>, inheritedCrop: List<PdfValue>, inheritedRotation: Int, depth: Int = 0) {
            require(depth <= 64 && visited.size < 100_000 && value != null && visited.add(value)) { "Cyclic PDF page tree" }
            val dictionary = file.dictionary(value) ?: error("PDF page dictionary")
            val resources = file.dictionary(dictionary["Resources"]) ?: inheritedResources
            val box = file.array(dictionary["MediaBox"]).ifEmpty { inheritedBox }
            val crop = file.array(dictionary["CropBox"]).ifEmpty { inheritedCrop }
            val rotation = file.number(dictionary["Rotate"], inheritedRotation.toDouble()).toInt()
            if (dictionary["Type"].name() == "Page") page(dictionary, resources, box, crop, rotation)
            else for (child in file.array(dictionary["Kids"])) walk(child, resources, box, crop, rotation, depth + 1)
        }
        walk(file.catalog()["Pages"], null, listOf(PdfNumber(0.0), PdfNumber(0.0), PdfNumber(612.0), PdfNumber(792.0)), emptyList(), 0)
        // Before the fonts are judged, since a music font often maps its glyphs to nothing.
        if (budget.music * 2 > budget.shown) throw SheetMusicException()
        require(budget.shown > 0 && budget.unreadable * 2 <= budget.shown) { "PDF has no readable font mapping" }
        require(failedPages * 2 <= pages.size) { "Most PDF pages are unreadable" }
        val lines = pages.sumOf { page -> page.lines.count { it.text.isNotBlank() } }
        require(!PdfPictureRows.isDrawn(pages.sumOf { it.pictureRows }, lines)) { "PDF draws its text as pictures" }
        val repeated = runningLines(pages)
        val stretches = stretches(pages)
        val isFooterLifted = hasLiftedFooter(pages)
        val firstPage = firstPageNumber(pages)
        val kept = pages.mapIndexed { index, page ->
            fun isRunning(line: Line) = line.text.trim().let { text ->
                text.all { it.isDigit() } || isPageCount(text, index + 1, pages.size) || signature(line, page.height) in repeated ||
                    runKey(line, isTop = line.y < page.height / 2) in stretches[index]
            }
            val isOnRunningLine = onBaselineOf(page.edges.filter { it.text.isNotBlank() && isRunning(it) })
            // A wide margin lifts a page number above the bottom band, so the page's lowest line is also dropped wherever in
            // the lower half it stands when it counts this page among the document's; a time signature never reads so.
            val lowest = lowestLine(page)
            val footer = if (isFooterLifted) liftedFooter(page) else null
            page.lines.filterNot { line ->
                isEdge(line.y, page.height) && (isRunning(line) || isOnRunningLine(line.y)) ||
                    line === lowest && line.y > page.height / 2 && (isPageCount(line.text.trim(), index + 1, pages.size) || firstPage != null && pageNumber(line) == firstPage + index) ||
                    line === footer
            }
        }
        return ChordSheet(pages = PdfParagraphs.lines(kept).map(ChordSheet::Page))
    }

    /**
     * Whether [text] holds half of a surrogate pair without the other half, which a broken font map can produce and
     * which becomes a `?` once the song is written as UTF-8.
     */
    internal fun hasLoneSurrogate(text: String): Boolean {
        var index = 0
        while (index < text.length) {
            val character = text[index]
            if (character.isHighSurrogate()) {
                if (index + 1 >= text.length || !text[index + 1].isLowSurrogate()) return true
                index += 2
            } else {
                if (character.isLowSurrogate()) return true
                index++
            }
        }
        return false
    }
}
