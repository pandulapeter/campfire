/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.svg.SvgPicture
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.presentation.ui.chords.drawChordDiagram
import com.pandulapeter.campfire.presentation.ui.drawing.StrokePiece
import com.pandulapeter.campfire.presentation.ui.drawing.drawStrokePiece
import com.pandulapeter.campfire.presentation.ui.drawing.on
import com.pandulapeter.campfire.presentation.ui.notation.NotationPainter
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystemPaint
import com.pandulapeter.campfire.presentation.ui.notation.drawNotationSystem
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import com.pandulapeter.campfire.presentation.ui.songView.formattingSpans
import com.pandulapeter.campfire.presentation.ui.songView.model.LayoutBudget
import com.pandulapeter.campfire.presentation.ui.svg.SvgPaint
import com.pandulapeter.campfire.presentation.ui.svg.SvgPainter
import com.pandulapeter.campfire.presentation.ui.svg.drawSvg
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext
import kotlin.math.ceil
import kotlin.math.round

/**
 * Draws and measures the texts of a [PrintDocument]. [textFontFamily] is the face the viewer sets lyrics in, and
 * [monospaceFontFamily] the one of its tablature and grids, so that the page reads like the screen. The songs' pictures
 * come from [pictures], none where it is null (each then a pale box).
 */
class PrintRenderer(
    private val measurer: TextMeasurer,
    private val monospaceFontFamily: FontFamily = FontFamily.Monospace,
    private val textFontFamily: FontFamily = FontFamily.Default,
    private val pictures: PrintPictures? = null,
) {

    /** What the pictures [source]'s songs name were read as, which the layout fits them by. */
    suspend fun imageSizesOf(source: PrintSource) = pictures?.sizesOf(source).orEmpty()
    /** The engraved tunes' outlines and words, laid out in [textFontFamily] in PDF points as the texts are. */
    private val notationPainter = NotationPainter(
        textMeasurer = measurer,
        density = Density(1f, 1f),
        textStyle = TextStyle(fontFamily = textFontFamily, fontFeatureSettings = "liga=0").withUnroundedAdvances(),
    )

    private val svgPainter = SvgPainter(measurer, textFontFamily)

    /** The laid out texts and painted notation systems of the pages drawn last, which the preview draws on every frame. */
    private val layouts = PrintPageCache { page ->
        PrintPageLayouts(
            texts = page.texts.map { text(it.text, it.style, it.formatting, it.hidden) },
            drawings = paintsOf(page.images.map { it.drawing }),
            notations = page.notations.map { notationPainter.paintSystem(it.drawing.systems[it.system], unitSize = it.scale) },
        )
    }

    /**
     * [drawings], those of one page, ready to draw, one that is repeated once for it all. A page draws no more of them than the
     * screen does of a whole song, each place one is repeated at counted, as a line may name thousands that take no room; the
     * rest are null.
     */
    private fun paintsOf(drawings: List<SvgPicture?>): List<SvgPaint?> {
        val paints = HashMap<SvgPicture, SvgPaint>()
        var length = 0L
        return drawings.map { drawing ->
            length += drawing?.textLength ?: 0
            drawing?.takeIf { length <= LayoutBudget.MAX_CHARACTERS }?.let { paints.getOrPut(it) { svgPainter.paint(it) } }
        }
    }

    private fun PrintStyle.toTextStyle(text: String) = TextStyle(
        color = Color(gray, gray, gray),
        fontFamily = if (monospace) monospaceFontFamily else textFontFamily,
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        fontFeatureSettings = if (tabular) "liga=0, tnum" else "liga=0",
        // A text of no direction of its own (the running order's) is read by its first letter, else left to right. Found here
        // rather than left to the platform, so that a line's pieces, which `readAsCut` marks by the same rule, read alike.
        textDirection = when (direction ?: text.directionFrom(0)) {
            WritingDirection.LEFT_TO_RIGHT -> TextDirection.Ltr
            WritingDirection.RIGHT_TO_LEFT -> TextDirection.Rtl
        },
    ).withUnroundedAdvances()

    private fun text(value: String, style: PrintStyle, formatting: List<Formatting> = emptyList(), hidden: List<Int> = emptyList()) = measurer.measure(
        text = value.withSpans(formatting, hidden),
        style = style.toTextStyle(value),
        softWrap = false,
        density = Density(1f, 1f),
        layoutDirection = if (style.isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr,
    )

    /**
     * The width of [value] in PDF points, which the layout measures by. Not cached: the wrapping measures many
     * intermediate substrings, and keeping all of them alive for the life of a large setlist would cost more than it saves.
     *
     * The advance the glyphs are drawn with, not the layout's size, which is rounded up to a whole point: a lyric padded
     * under a wide chord adds the rounding of every padding space it measures, and comes out a space short of where the
     * chord row, measuring the chord and its gap, puts the next chord - which then hangs a letter late, on the page and
     * for the import. A text holding right-to-left letters may not end where its caret does, so it spans its glyphs.
     */
    fun width(value: String, style: PrintStyle): Float {
        if (value.isEmpty()) return 0f
        val layout = text(value, style)
        if (!style.isRightToLeft && value.none { isStrongRtl(it.code) }) return layout.getHorizontalPosition(value.length, usePrimaryDirection = true)
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        for (offset in value.indices) {
            val box = layout.getBoundingBox(offset)
            left = minOf(left, box.left)
            right = maxOf(right, box.right)
        }
        return right - left
    }

    /**
     * A lyric row laid out as it is drawn, and where the chords at [offsets] hang from, found as the screen's
     * `SongLineWithChords` finds them: where the run a chord lands in reads the paragraph's way, the caret position is
     * its character's starting edge; where it reads the other way, the caret at the run's boundary stands with the run
     * before, so the character's own box says where it starts.
     */
    fun lyricLayout(value: String, style: PrintStyle, formatting: List<Formatting>, offsets: List<Int>): PrintLyricLayout {
        val layout = text(value, style, formatting)
        val isLineRightToLeft = style.isRightToLeft
        return PrintLyricLayout(
            width = layout.size.width.toFloat(),
            anchors = offsets.map { requested ->
                val offset = requested.coerceIn(0, value.length)
                val isRunRightToLeft = if (offset < value.length) layout.getBidiRunDirection(offset) == ResolvedTextDirection.Rtl else isLineRightToLeft
                val x = if (isRunRightToLeft == isLineRightToLeft) {
                    layout.getHorizontalPosition(offset, usePrimaryDirection = true)
                } else {
                    layout.getBoundingBox(offset).let { if (isRunRightToLeft) it.right else it.left }
                }
                PrintChordAnchor(x, isRunRightToLeft, end = if (offset < value.length) layout.getBoundingBox(offset).let { if (isRunRightToLeft) it.left else it.right } else x)
            },
            baseline = layout.firstBaseline,
        )
    }

    /**
     * Draws [page] on white, [scale] being the size of a PDF point in the pixels of [scope], its pictures from [decoded]
     * (the file's, decoded for the page) or else as the preview has them.
     */
    fun draw(scope: DrawScope, page: PrintPage, scale: Float, decoded: Map<PrintImage, Painter?>? = null) = with(scope) {
        drawRect(Color.White)
        scale(scale, scale, pivot = Offset.Zero) {
            val pageLayouts = layouts.of(page)
            page.images.zip(pageLayouts.drawings).forEach { (image, drawing) ->
                if (drawing != null) {
                    drawSvg(drawing, topLeft = Offset(image.x, image.y), size = Size(image.width, image.height), colorOf = ::printedSvgColor)
                    return@forEach
                }
                val painter = if (image.drawing != null) null else if (decoded != null) decoded[image] else pictures?.previewPainterOf(image, pictureCount = page.images.size)
                translate(image.x, image.y) {
                    val size = Size(image.width, image.height)
                    if (painter == null) drawRect(PICTURE_PLACEHOLDER_COLOR, size = size) else with(painter) { draw(size, colorFilter = PRINTED_GRAYS.takeIf { decoded == null || page.marks.isNotEmpty() }) }
                }
            }
            page.boxes.forEach { box -> drawBox(box) }
            page.rules.forEach { rule ->
                drawRect(
                    color = Color(rule.gray, rule.gray, rule.gray),
                    topLeft = Offset(rule.x, rule.y),
                    size = Size(rule.width, rule.height),
                )
            }
            drawMarks(page, LyricMark.Tool.HIGHLIGHTER, scale)
            page.texts.zip(pageLayouts.texts).forEach { (item, layout) -> if (item.isDrawn) drawText(layout, topLeft = Offset(item.x, item.y)) }
            drawMarks(page, LyricMark.Tool.PEN, scale)
            page.diagrams.forEach { diagram ->
                translate(diagram.x, diagram.y) {
                    drawChordDiagram(
                        geometry = diagram.geometry,
                        area = Size(diagram.width, diagram.height),
                        lineColor = Color.Black,
                        mutedColor = DIAGRAM_MUTED_COLOR,
                        rootColor = DIAGRAM_ROOT_COLOR,
                        backgroundColor = Color.White,
                        textMeasurer = measurer,
                        fontFamily = textFontFamily,
                        // One pixel of the page image rather than one point, which would be three of them.
                        minimumStroke = 1f / scale,
                    )
                }
            }
            page.notations.zip(pageLayouts.notations).forEach { (notation, system) ->
                translate(notation.x, notation.y) {
                    drawNotationSystem(
                        system = system,
                        top = 0f,
                        scale = notation.scale,
                        unitSize = notation.scale,
                        color = Color.Black,
                        // With backgrounds this is their color, on which the names are drawn in black.
                        chordColor = if (notation.hasChordBackgrounds) CHORD_BACKGROUND_COLOR else Color.Black,
                        hasChordBackgrounds = notation.hasChordBackgrounds,
                        background = Color.White,
                    )
                }
            }
        }
    }

    /** The same shaping as drawText, including fallback glyphs, surrogate pairs and combining characters. */
    internal suspend fun selectableText(page: PrintPage): List<PrintPdfText> = buildList {
        var characters = 0
        // The page was just drawn, so its layouts are the ones drawn.
        val pageLayouts = layouts.of(page).texts
        for ((run, item) in page.texts.withIndex()) {
            if (!item.isSelectable) continue
            val layout = pageLayouts[run]
            val padding = item.text.paddingRuns()
            val clusters = mutableListOf<PrintPdfText>()
            var offset = 0
            while (offset < item.text.length) {
                if (++characters % 256 == 0) yield()
                val start = offset
                val box = layout.getBoundingBox(offset)
                fun next() {
                    offset += if (item.text[offset].isHighSurrogate() && item.text.getOrNull(offset + 1)?.isLowSurrogate() == true) 2 else 1
                }
                next()
                // A shaped cluster shares a rectangle. Keep it as one Unicode mapping rather than overlaying copies.
                while (offset < item.text.length && offset - start < 62) {
                    val following = layout.getBoundingBox(offset)
                    if (following != box && following.width != 0f) break
                    next()
                }
                // The chord layout adds invisible wrap opportunities and marks, the direction marks closing in a piece
                // read against its line among them, which are not song content, as the isolates a sentence puts around
                // the texts it names are not, and makes the spaces under a chord non-breaking: those are written as the
                // spaces they are, and only the padding as the no-break spaces it is, which the import leaves out of the
                // words it reads back.
                val value = buildString {
                    for (index in start until offset) when (val character = item.text[index]) {
                        '\u200B', '\u200E', '\u200F', '\u2066', '\u2067', '\u2068', '\u2069', PADDING_MARK -> Unit
                        PADDING -> append(if (padding[index]) PADDING else ' ')
                        else -> append(character)
                    }
                }
                // A cluster of nothing but the chord layout's marks is left out.
                if (value.isEmpty()) continue
                clusters += PrintPdfText(value, item.x + box.left, item.y + box.top,
                    box.width.coerceAtLeast(0.001f), box.height.coerceAtLeast(0.001f), item.style, run,
                    isRtl = layout.getBidiRunDirection(start) == ResolvedTextDirection.Rtl)
            }
            // A cluster is written on the bottom of its box, and the boxes of two faces differ: that of a word in a
            // face the platform falls back to is taller or shorter than that of the space beside it, which a reader would take for a line of their own.
            val tallest = clusters.maxByOrNull { it.height } ?: continue
            clusters.mapTo(this) { it.copy(y = tallest.y, height = tallest.height) }
        }
    }

    /**
     * The PDF file of [document], each page drawn as an image with matching invisible, selectable text, written into
     * [sink] page by page.
     *
     * @param drawingContext Where each page is drawn and its text read: the main thread in the app, since Compose lays
     * every text out through a cache the whole process shares, which on iOS is a map nothing locks. Only the pixels are
     * packed and the file written in the caller's context.
     * @param onPage Called with the number of pages done after each page is added to the file.
     */
    suspend fun pdf(document: PrintDocument, title: String, sink: ExportSink, drawingContext: CoroutineContext, onPage: (done: Int) -> Unit = {}) {
        val writer = PrintPdfWriter(document.width, document.height, title, sink)
        val scale = 3f // 216 dpi: text remains sharp at its physical print size.
        val width = ceil(document.width * scale).toInt()
        val height = ceil(document.height * scale).toInt()
        // A page is an 18 MB native bitmap whose memory Skia frees only when its wrapper happens to be collected, and wasm
        // memory never shrinks, so one bitmap and one set of buffers serve every page: draw paints the whole page white
        // before anything else, and addPage has compressed the packed page into its own output by the time it returns.
        val bitmap = ImageBitmap(width, height)
        val canvas = Canvas(bitmap)
        val drawScope = CanvasDrawScope()
        val pixels = IntArray(width * PDF_BAND_ROWS)
        // One array for each kind of page, made for the first of it.
        val packed = HashMap<PrintPixels, ByteArray>()
        document.pages.forEachIndexed { index, page ->
            coroutineContext.ensureActive()
            val kind = PrintPixels.of(page)
            val decoded = if (page.images.isNotEmpty()) pictures?.decodedFor(page, scale).orEmpty() else null
            val pagePacked = packed.getOrPut(kind) { ByteArray(kind.rowBytes(width) * height) }
            val text = withContext(drawingContext) {
                drawScope.draw(Density(1f), LayoutDirection.Ltr, canvas, Size(width.toFloat(), height.toFloat())) {
                    draw(this, page, scale, decoded)
                }
                selectableText(page)
            }
            for (top in 0 until height step PDF_BAND_ROWS) {
                coroutineContext.ensureActive()
                yield()
                val rows = minOf(PDF_BAND_ROWS, height - top)
                bitmap.readPixels(pixels, startY = top, width = width, height = rows)
                kind.pack(pixels, width, rows, pagePacked, top)
            }
            writer.addPage(width, height, pagePacked, text, kind)
            onPage(index + 1)
            yield()
        }
        writer.finish()
    }
}

/**
 * What [PrintRenderer] lays out of a page: one layout for each of its [PrintPage.texts], one paint for each of its
 * notations and of its [PrintPage.images] that is a drawing.
 */
private class PrintPageLayouts(val texts: List<TextLayoutResult>, val drawings: List<SvgPaint?>, val notations: List<NotationSystemPaint>)

private fun String.withSpans(formatting: List<Formatting>, hidden: List<Int>): AnnotatedString {
    if (formatting.isEmpty() && hidden.isEmpty()) return AnnotatedString(this)
    return buildAnnotatedString {
        append(this@withSpans)
        formattingSpans(formatting, background = null).forEach { addStyle(it.item, it.start, it.end) }
        hidden.forEach { addStyle(SpanStyle(color = Color.Transparent), it, it + 1) }
    }
}

// The page is gray, so the root a diagram draws in the accent on screen is a mid gray here, darker than the paler shade a
// keyboard's other pressed keys are mixed from it and white, and lighter than the black of every other dot.
private val DIAGRAM_ROOT_COLOR = Color(110, 110, 110)
private val CHORD_BACKGROUND_COLOR = Color(CHORD_BACKGROUND_GRAY, CHORD_BACKGROUND_GRAY, CHORD_BACKGROUND_GRAY)
private val DIAGRAM_MUTED_COLOR = Color(90, 90, 90)

/**
 * The grays of [printGray], so that the preview shows a picture as the file holds it, and a page in colour for its strokes
 * holds it as any other page does. Made on its first draw: the web
 * build may set a top-level value up before anything of its file is used, and a color filter needs the graphics library,
 * which the PDF's own writing (and its tests in a browser) never loads.
 */
private val PRINTED_GRAYS by lazy {
    ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.299f, 0.587f, 0.114f, 0f, 0f,
                0.299f, 0.587f, 0.114f, 0f, 0f,
                0.299f, 0.587f, 0.114f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

/** An SVG color in the gray it prints as, a picture's own black where it names none. */
private fun printedSvgColor(color: Int?): Color = printGray(color ?: 0).let { Color(it, it, it) }

/** Where a picture that cannot be decoded, is still being decoded for the preview, or is past what a page draws, stands. */
private val PICTURE_PLACEHOLDER_COLOR = Color(230, 230, 230)

/** The rows of a page read out of the bitmap at a time, which is as often as an export checks whether it was cancelled. */
private const val PDF_BAND_ROWS = 64

/**
 * The luminance of an ARGB pixel by the Rec. 601 weights. Most print content is black on white, but colour emoji in a
 * title or a lyric are drawn in colour, and a single channel would turn a red flame white.
 */
internal fun printGray(argb: Int): Int {
    val red = argb shr 16 and 255
    val green = argb shr 8 and 255
    val blue = argb and 255
    return (299 * red + 587 * green + 114 * blue) / 1000
}

/**
 * Which characters of a padded lyric are padding: the no-break spaces after a [PADDING_MARK], a second one right after
 * it closing the run.
 */
internal fun String.paddingRuns() = BooleanArray(length).also { runs ->
    var isPadding = false
    forEachIndexed { index, character ->
        isPadding = if (character == PADDING_MARK) !isPadding || getOrNull(index - 1) != PADDING_MARK else character == PADDING && isPadding
        runs[index] = character == PADDING && isPadding
    }
}

/** Draws the strokes of [tool] on [page], in the colours of a light theme's page. */
private fun DrawScope.drawMarks(page: PrintPage, tool: LyricMark.Tool, scale: Float) = page.marks.forEach { mark ->
    // Two parts of a stroke meet between two pixels: a pixel each covers half of would show a seam.
    fun snapped(edge: Float) = if (edge.isInfinite()) edge else round(edge * scale) / scale
    val piece = StrokePiece(row = 0, points = mark.points, left = mark.left, right = mark.right, top = snapped(mark.top), bottom = snapped(mark.bottom))
    if (mark.tool == tool) drawStrokePiece(piece, tool, mark.color.on(Color.White, tool), mark.fontSize)
}

private fun DrawScope.drawBox(box: PrintBox) {
    val topLeft = Offset(box.x, box.y)
    val size = Size(box.width, box.height)
    val corner = CornerRadius(box.cornerRadius)
    box.fillGray?.let { drawRoundRect(Color(it, it, it), topLeft, size, corner) }
    box.strokeGray?.let { drawRoundRect(Color(it, it, it), topLeft, size, corner, style = Stroke(box.lineWidth)) }
}
