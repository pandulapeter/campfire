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
import com.pandulapeter.campfire.data.model.importing.ProtectedDocumentException
import com.pandulapeter.campfire.data.model.importing.SheetMusicException
import com.pandulapeter.campfire.data.formats.document.PdfContentInterpreter.Point
import com.pandulapeter.campfire.data.formats.document.PdfContentInterpreter.State
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Line
import com.pandulapeter.campfire.data.formats.document.PdfLineLayout.Positioned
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
import com.pandulapeter.campfire.data.formats.document.PdfRunningLines.withSharedMargins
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

    /** How many times the size of its page's text a title is at least. */
    private const val TITLE_SIZE = 1.15

    /**
     * The content interpreted and the stream input read in one document, re-reading included. Every distinct stream fits
     * in the decoded cap of [ImportLimits.MAX_IMPORT_SIZE], so this leaves about three times that for header and footer
     * forms and for contents shared between pages before the document is taken for a hostile one.
     */
    internal const val MAX_INTERPRETED_BYTES = 4L * ImportLimits.MAX_IMPORT_SIZE
    /**
     * [edges] are the lines of the page's top and bottom margins laid out across the whole width, as a header or a footer
     * is printed: a page short of text can be read as columns, which would cut a running line into parts that no other
     * page's running line matches. [head] and [foot] are the page's highest and lowest row laid out so where they stand inside those margins.
     */
    internal data class Page(val lines: List<Line>, val height: Double, val edges: List<Line> = emptyList(), val pictureRows: Int = 0, val head: List<Line> = emptyList(), val foot: List<Line> = emptyList(), val isUnread: Boolean = false) {
        /** The last of the lines in type larger than the page's text that open it: its title, under any header set as large. */
        val title: Line? by lazy(LazyThreadSafetyMode.NONE) {
            val sizes = lines.associateWith { line -> line.spans.filter { it.text.isNotBlank() }.map { it.size } }.filterValues { it.isNotEmpty() }
            val textSize = sizes.values.flatten().sorted().let { it.getOrElse(it.size / 2) { 0.0 } }
            fun isLarge(line: Line) = sizes.getValue(line).min() > textSize * TITLE_SIZE
            sizes.keys.sortedBy { it.y }.dropWhile { !isLarge(it) }.takeWhile(::isLarge).lastOrNull()?.takeIf { it.y < height / 2 }
        }
        private val headEnd = head.maxOfOrNull { it.y + reach(it) }
        private val footStart = foot.minOfOrNull { it.y - reach(it) }

        private fun reach(line: Line) = (line.spans.maxOfOrNull { it.size } ?: 1.0) / 5

        /** Whether a line at [y] stands in a margin. */
        fun isMargin(y: Double) = isEdge(y, height) || headEnd != null && y <= headEnd || footStart != null && y >= footStart
    }

    /**
     * Throws a [SheetMusicException] for engraved music, whose letters are fewer than its notes: a song's words outnumber
     * them, a [ProtectedDocumentException] for an encrypted document, and an [UnreadableDocumentException] for a whole one
     * with no text to read. A page that cannot be read says so ([ChordSheet.Page.isUnread]), with what text of it could.
     */
    suspend fun extract(bytes: ByteArray): ChordSheet {
        val file = PdfFile(bytes)
        val pages = mutableListOf<Page>()
        val fonts = mutableMapOf<PdfDictionary, PdfFont>()
        val failedFonts = mutableSetOf<PdfDictionary>()
        val visited = mutableSetOf<PdfValue>()
        val budget = PdfContentBudget()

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

        /** The stream [value] names, or null after telling [onLost] where the file had one that cannot be read; what is no stream shows nothing. */
        fun contentStream(value: PdfValue?, onLost: () -> Unit): ByteArray? = try {
            if (file.isLost(value)) onLost()
            file.stream(value)
        } catch (exception: PdfLimitException) {
            throw exception
        } catch (exception: Exception) {
            if (file.isEncrypted) throw exception
            onLost()
            null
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
            var isUnread = false
            val streams = (if (contents is PdfArray) contents.values else listOf(dictionary["Contents"])).mapNotNull { part -> contentStream(part) { isUnread = true } }
            check(streams.isNotEmpty() || !isUnread) { "PDF page contents are missing" }
            val length = streams.sumOf { it.size.toLong() + 1 }
            requireWithinLimit(length <= ImportLimits.MAX_IMPORT_SIZE) { "PDF page content limit" }
            budget.chargeWork(length)
            val data = ByteArray(length.toInt())
            var at = 0
            for (stream in streams) { stream.copyInto(data, at); at += stream.size; data[at++] = 10 }
            val sheet = PdfClip.of(listOf(x0, y0, x1, y1), ::point)!!
            // A crop box that is none or lies off the page is ignored.
            val cropped = PdfClip.of(crop.map { file.number(it) }, ::point)?.within(sheet)?.takeIf { it.left < it.right && it.top < it.bottom }
            interpreter.interpret(data, resources, State(clip = cropped ?: sheet))
            // Laying a page out takes as long as reading it.
            yield()
            val height = if (rotate in listOf(90, 270)) x1 - x0 else y1 - y0
            val glyphs = PdfChordDiagrams.withoutDiagrams(PdfAccents.composed(PdfClip.visible(interpreter.glyphs)))
            val edges = rows(glyphs.filter { isEdge(it.y, height) }, budget::chargeText)
            val pictureRows = PdfPictureRows.textlessRows(interpreter.pictures, interpreter.glyphs.map { it.y }, height)
            val drawn = glyphs.filter { it.span.text.isNotBlank() }
            // The row at the page's first or last baseline, which another at a different height beside it may be part of, but no page's only one.
            fun row(end: Positioned?, isMargin: (Double) -> Boolean): List<Line> {
                if (end == null || !isMargin(end.y) || isEdge(end.y, height)) return emptyList()
                val (row, others) = glyphs.partition { abs(it.y - end.y) < end.span.size / 2 }
                return if (others.any { it.span.text.isNotBlank() }) rows(row, budget::chargeText) else emptyList()
            }
            val head = row(drawn.minByOrNull { it.y }) { it < height / 2 }
            val foot = row(drawn.maxByOrNull { it.y }) { it > height / 2 }
            return Page(buildLines(glyphs, height, budget::chargeText), height, edges, pictureRows, head, foot, isUnread)
        }

        // A malformed page costs only itself: its slot stays, empty, so that page numbers and the running lines still
        // count it and the import can name it, and it counts as unreadable, so that a document of one bad page is still unreadable as a whole.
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
                budget.shown++; budget.unreadable++
                Page(emptyList(), 792.0, isUnread = true)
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
        // Damage, not a scan: said before anything is asked of the text, which the missing pages say nothing about.
        check(pages.count { it.isUnread && it.lines.isEmpty() } * 2 <= pages.size) { "Most PDF pages are unreadable" }
        // Before the fonts are judged, since a music font often maps its glyphs to nothing.
        if (budget.music * 2 > budget.shown) throw SheetMusicException()
        requireReadable(budget.shown > 0 && budget.unreadable * 2 <= budget.shown) { "PDF has no readable font mapping" }
        val lines = pages.sumOf { page -> page.lines.count { it.text.isNotBlank() } }
        requireReadable(!PdfPictureRows.isDrawn(pages.sumOf { it.pictureRows }, lines)) { "PDF draws its text as pictures" }
        val laidOut = withSharedMargins(pages)
        val repeated = runningLines(laidOut)
        val stretches = stretches(laidOut)
        val isFooterLifted = hasLiftedFooter(laidOut)
        val firstPage = firstPageNumber(laidOut)
        val kept = laidOut.mapIndexed { index, page ->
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
                page.isMargin(line.y) && (isRunning(line) || isOnRunningLine(line.y)) ||
                    line === lowest && line.y > page.height / 2 && (isPageCount(line.text.trim(), index + 1, pages.size) || firstPage != null && pageNumber(line) == firstPage + index) ||
                    line === footer
            }
        }
        return ChordSheet(pages = PdfParagraphs.lines(kept).mapIndexed { index, lines -> ChordSheet.Page(lines, isUnread = pages[index].isUnread) })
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
