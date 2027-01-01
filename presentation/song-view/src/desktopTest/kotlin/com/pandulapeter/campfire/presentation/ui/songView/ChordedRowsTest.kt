/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.chordpro.model.InlineLength
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.ui.drawing.MarkedLine
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.registerComposeUiRuntime
import com.pandulapeter.campfire.presentation.ui.songLayout.BREAK_OPPORTUNITY
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import com.pandulapeter.campfire.presentation.ui.songLayout.extraRoom
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.songLayout.widestLinePicture
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Made-up lines of Latin, Hebrew, and both, some with pictures, markup, or a word wider than the column, at any width and text size, laid out by [ChordedRows] over the real text
 * engine: against the same line with a chord row over every row, nothing but the empty chord rows is gone.
 */
internal class ChordedRowsTest {

    init {
        registerComposeUiRuntime()
    }

    private val resolver = createFontFamilyResolver()

    /** The app's own face: the system's differ from one operating system to the next, and so would the rows and their heights. */
    private val inter = FontFamily(
        listOf("inter_regular" to FontWeight.Normal, "inter_bold" to FontWeight.Bold).map { (name, weight) ->
            Font(identity = name, data = File(System.getProperty("campfire.presentationResources"), "commonMain/composeResources/font/$name.ttf").readBytes(), weight = weight)
        },
    )

    @Test
    fun `a line keeps every row and every letter's place in it as its empty chord rows go`() = forEachLine { case ->
        val (even, drawn) = case.even to case.drawn
        assertEquals(even.lineCount, drawn.lineCount, "$case")
        even.layoutInput.text.text.forEachIndexed { offset, letter ->
            assertEquals(even.getLineForOffset(offset), drawn.getLineForOffset(offset), "The row of $offset of $case")
            if (letter.isWhitespace() || letter in UNSEEN) return@forEachIndexed
            assertEquals(even.getBoundingBox(offset).left, drawn.getBoundingBox(offset).left, 1f, "Where \"$letter\" at $offset starts in $case")
        }
    }

    @Test
    fun `a line that mixes directions is laid out as with a chord row over every row`() = forEachLine { case ->
        if (!case.isMixed) return@forEachLine
        val (even, drawn) = case.even to case.drawn
        assertEquals(even.size, drawn.size, "$case")
        even.layoutInput.text.text.indices.forEach { assertEquals(even.getBoundingBox(it), drawn.getBoundingBox(it), "The place of $it of $case") }
    }

    @Test
    fun `only the rows with a chord have room for one`() = forEachLine { case ->
        (0 until case.drawn.lineCount).forEach { row ->
            val (even, drawn) = listOf(case.even, case.drawn).map { it.getLineBottom(row) - it.getLineTop(row) }
            val expected = if (case.drawn.hasChordRow(row, case.positions) || row in case.hangingRows || row - 1 in case.hangingRows) even else case.measurements.lyricsLineHeight + case.pictureRoomOf(row)
            assertEquals(expected, drawn, ROUNDING, "Row $row of $case")
            // Where its words are lit as they are sung: never on the chords of the row under it.
            if (!case.drawn.hasChordRow(row, case.positions)) {
                assertTrue(case.measurements.lyricsRowAround(case.drawn.getLineBaseline(row)).endInclusive <= case.drawn.getLineBottom(row) + ROUNDING, "Row $row of $case")
            }
        }
    }

    @Test
    fun `every chord is drawn where it was and clear of the other chords and of the row over it`() = forEachLine { case ->
        val before = case.chordsOn(case.even)
        val after = case.chordsOn(case.drawn)
        before.zip(after).forEach { (old, new) -> assertEquals(old.left, new.left, 1f, "$case") }
        after.forEachIndexed { index, chord ->
            val row = case.drawn.getLineForOffset(case.positions[index])
            assertEquals(case.drawn.getLineTop(row), chord.top, "$case")
            after.take(index).forEach { assertTrue(!it.deflate(0.5f).overlaps(chord.deflate(0.5f)), "Chord $index at $chord is over the one at $it in $case") }
            if (row > 0) assertTrue(case.drawn.getLineBaseline(row - 1) + case.descent <= chord.top + ROUNDING, "Chord $index at $chord is on the row over it in $case")
        }
    }

    @Test
    fun `a stroke drawn on a word stays on it in the same row`() = forEachLine { case ->
        val (even, drawn) = listOf(case.even, case.drawn).map { layout -> MarkedLine(case.density, WordPlaces(), layout = { layout }) }
        case.drawn.layoutInput.text.text.indices.filter { case.drawn.layoutInput.text.text[it].isLetter() }.forEach { offset ->
            val row = case.drawn.getLineForOffset(offset)
            val baseline = case.drawn.getLineBaseline(row)
            val center = Offset(case.drawn.getBoundingBox(offset).center.x, baseline - 2f)
            val mark = assertNotNull(drawn.markOf(listOf(center, center + Offset(2f, 1f)), LyricMark.Tool.PEN, LyricMark.Color.RED))
            listOf(drawn to case.drawn, even to case.even).forEach { (line, layout) ->
                val first = line.piecesOf(mark).single().points.first()
                assertEquals(center.x, first.x, 1.5f, "$case")
                assertEquals(-2f, first.y - layout.getLineBaseline(row), 1.5f, "$case")
            }
        }
    }

    @Test
    fun `a line whose font has changed since it was laid out is laid out again and one asked while measuring is measured again`() {
        val case = List(LINES) { Case(Random(it), it) }.first { it.drawn.layoutInput.text.paragraphStyles.isNotEmpty() }
        // Each hears of a font by itself: the line cut into its rows and the one it was cut from.
        listOf(true, false).forEach { isCut ->
            var isStale by mutableStateOf(false)
            val rows = case.rowsOf { it.annotatedString.paragraphStyles.isNotEmpty() == isCut && isStale }
            var isRead = false
            val before = Snapshot.observe(readObserver = { isRead = true }) { rows.layoutAt(case.drawn.size.width) }
            assertTrue(isRead, "A font arriving measures nothing.")
            assertSame(before, rows.layoutAt(case.drawn.size.width))
            isStale = true
            assertNotSame(before, rows.layoutAt(case.drawn.size.width))
        }
    }

    @Test
    fun `a line with a word wider than its column loses its empty chord rows or none`() {
        val cases = List(LINES) { Case(Random(it), it) }.filter { it.hasWideWord && !it.isMixed && it.even.rowsHolding(it.positions).size + 2 * it.hangingRows.size < it.even.lineCount }
        val (kept, lost) = cases.partition { it.drawn.size == it.even.size }
        assertTrue(kept.isNotEmpty() && lost.isNotEmpty(), "${kept.size} kept them and ${lost.size} lost them.")
    }

    /** Drawn on the page at one width and shown at another, each stroke is where it was before any row was without a chord row. */
    @Test
    fun `a line of a song drawn on is laid out with a chord row over every row at any width with every stroke in its place`() = repeat(DRAWN_LINES) { seed ->
        val cases = listOf(1f, 0.6f, 1.5f).map { Case(Random(seed), seed, widthScale = it) }
        val composed = cases.map { it.composed() }
        composed.zip(cases).forEach { (layout, case) ->
            assertEquals(case.even.size, layout.size, "$case")
            case.even.layoutInput.text.text.indices.forEach { assertEquals(case.even.getBoundingBox(it), layout.getBoundingBox(it), "The place of $it of $case") }
        }
        val drawn = composed.first()
        val random = Random(seed)
        val fontSize = cases.first().fontSize
        val lines = List(STROKES) {
            val start = Offset(random.nextFloat() * drawn.size.width, random.nextFloat() * drawn.size.height)
            listOf(start, start + Offset(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f) * (fontSize * random.nextInt(1, 9)))
        }
        val boxes = (1 until drawn.lineCount).map { row ->
            val word = drawn.getBoundingBox(drawn.getLineStart(row))
            val bounds = Rect(word.left - 2f, drawn.getLineBaseline(row - 1) - fontSize, word.left + fontSize * 4, drawn.getLineBaseline(row) + 4f)
            listOf(bounds.topLeft, bounds.topRight, bounds.bottomRight, bounds.bottomLeft, bounds.topLeft)
        }
        (lines + boxes).forEach { points ->
            val mark = assertNotNull(MarkedLine(cases.first().density, WordPlaces(), layout = { drawn }).markOf(points, LyricMark.Tool.PEN, LyricMark.Color.RED))
            composed.zip(cases).forEach { (layout, case) ->
                val (shown, expected) = listOf(layout, case.even).map { MarkedLine(case.density, WordPlaces(), layout = { it }).piecesOf(mark).map { piece -> piece.points } }
                assertEquals(expected, shown, "The stroke through $points of $case")
            }
        }
    }

    @Test
    fun `a picture that hangs below its words is as far from the row under it as with a chord row over every row`() {
        var hangingCount = 0
        forEachLine { case ->
            case.hangingRows.forEach { row ->
                if (row + 1 == case.drawn.lineCount) return@forEach
                hangingCount++
                val (even, drawn) = listOf(case.even, case.drawn).map { it.getLineBaseline(row + 1) - it.getLineBaseline(row) }
                assertTrue(drawn >= even - ROUNDING, "Row $row of $case is $drawn from the next one rather than $even")
            }
        }
        assertTrue(hangingCount > LINES / 50, "Only $hangingCount pictures hung over another row.")
    }

    private fun forEachLine(check: (Case) -> Unit) {
        var changedCount = 0
        repeat(LINES) { seed ->
            val case = Case(Random(seed), seed)
            check(case)
            if (case.drawn.size.height < case.even.size.height) changedCount++
        }
        assertTrue(changedCount > LINES / 10, "Only $changedCount of the lines had an empty chord row.")
    }

    private inner class Case(random: Random, private val seed: Int, widthScale: Float = 1f) {
        private val isRightToLeft = random.nextInt(3) == 0
        private val mixing = if (random.nextBoolean()) 0 else random.nextInt(2, 6)
        val density = Density(1f, fontScale = random.nextInt(7, 31) / 10f)
        private val measurer = TextMeasurer(resolver, LocaleList("en"), density, LayoutDirection.Ltr)
        private val style = TextStyle(
            fontFamily = inter,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
            textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
        )
        val measurements = SongTextMeasurements(measurer, style, style.copy(fontWeight = FontWeight.Bold), style)

        private val words = List(random.nextInt(3, 22)) { index ->
            val isHebrew = isRightToLeft != (mixing > 0 && random.nextInt(mixing) == 0)
            val word = if (random.nextInt(12) == 0) "${random.nextInt(1, 2_000)}" else (if (isHebrew) HEBREW else LATIN).random(random)
            when (random.nextInt(9)) {
                0 -> "$word,"
                1 -> "($word)"
                2 -> if (random.nextInt(4) == 0) word.repeat(random.nextInt(4, 12)) else word
                else -> word
            } + if (index % 7 == 6) " -" else ""
        }
        private val written = words.joinToString(" ").let { text ->
            val starts = words.runningFold(0) { start, word -> start + word.length + 1 }.dropLast(1)
            val among = random.nextInt(1, 8)
            val holders = starts.filter { random.nextInt(among) == 0 }.ifEmpty { listOf(starts.random(random)) }
            // Chords within a long word pad it wider still.
            val within = starts.zip(words).filter { (_, word) -> word.length > LONG_WORD }.flatMap { (start, word) -> word.indices.filter { it > 0 && random.nextInt(5) == 0 }.map { start + it } }
            // Some stand over no words of their own: `home,[D]   [G]`.
            val wordless = if (random.nextInt(3) == 0) listOf(text.length, text.length + 4) else emptyList()
            ChordProLine.Lyrics(if (wordless.isEmpty()) text else "$text    ", ((holders + within).sorted() + wordless).map { ChordProLine.Lyrics.Chord(position = it, name = CHORDS.random(random), isAnnotation = false) })
                .copy(
                    pictures = if (random.nextInt(4) == 0) starts.filter { random.nextInt(4) == 0 }.map { random.nextPicture(it) } else emptyList(),
                    formatting = if (random.nextInt(3) == 0) List(random.nextInt(1, 4)) { random.nextFormatting(text.length) } else emptyList(),
                )
        }
        val fontSize = with(density) { style.fontSize.toPx() }
        private val width = (fontSize * random.nextInt(8, 40) * widthScale).toInt()
        private val names = written.chords.map(measurements::chordLayout)
        private val rooms = written.withPictureRooms(fontSize, measurements.paddingWidth, width.toFloat())
        private val line = rooms.line.padLyricsToFitChords(
            chordWidths = names.map { it.size.width.toFloat() },
            gap = density.chordGapOf(fontSize, hasBackgrounds = false),
            paddingWidth = measurements.paddingWidth,
            measureWidth = measurements::fragmentWidth,
            widestJoined = widestLinePicture(em = fontSize, columnWidth = width.toFloat()),
            paragraphDirection = if (isRightToLeft) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT,
        )
        private val leading = measurements.lyricsLineHeight - measurements.lyricsTextHeight
        private val chordLineHeight = names.maxOf { it.size.height }
        private val chorded = chordedLyricsStyleOf(
            line = written,
            lyricsStyle = style,
            textMeasurements = measurements,
            chordLineHeight = chordLineHeight,
            distance = rooms.boxes.extraRoom(fontSize, measurements.lyricsAscent, chordRow = chordLineHeight.toFloat()),
            lyricsLeading = leading,
            lift = chordedLyricsLift(written.text, fontSize = fontSize, leading = leading.toFloat()),
            density = density,
            keepsWords = true,
        )
        val positions = line.chords.map { it.position }

        /** A number reads from the left. */
        val isMixed = words.any { word -> word.any { isStrongRtl(it.code) } != isRightToLeft }
        val descent = measurer.measure("gjpqy", style.copy(lineHeight = TextUnit.Unspecified)).let { it.size.height - it.firstBaseline }

        private val hanging = rooms.boxes.indices.filter { rooms.boxes[it].foot < 0f }.map { line.pictures[it].position }

        private val text = formattedText(line.text, line.formatting, background = Color.White)

        val hasWideWord = words.any { measurer.measure(it, style).size.width > width }

        /** The line with a chord row over every row. */
        val even = measurer.measure(text, chorded, constraints = Constraints.fixedWidth(width))
        private val rows = rowsOf()
        val drawn = rows.layoutAt(width)

        fun rowsOf(hasStaleFonts: (MultiParagraphIntrinsics) -> Boolean = { it.hasStaleResolvedFonts }) = ChordedRows(
            text = text,
            chordPositions = positions,
            hangingPositions = hanging,
            style = chorded,
            chordlessStyleOf = { characters, followsChords -> chordlessRowStyle(boxes = boxesIn(characters), followsChords = followsChords, fontSize = fontSize, textMeasurements = measurements) },
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            fontFamilyResolver = resolver,
            localeList = LocaleList("en"),
            hasStaleFonts = hasStaleFonts,
        )

        /** The rows with a picture that hangs below its words. */
        val hangingRows = drawn.rowsHolding(hanging)

        /** The line as the page of a song drawn on composes it. */
        fun composed(): TextLayoutResult {
            val scene = ImageComposeScene(width = width, height = 1, density = density) {
                MaterialTheme {
                    CompositionLocalProvider(LocalKeepsChordRows provides true, LocalLinePictureWidth provides width.toFloat()) {
                        Layout(content = { SongLineWithChords(line = written, lyricsStyle = style, textMeasurements = measurements) }) { measurables, _ ->
                            val placeable = measurables.single().measure(Constraints.fixedWidth(width))
                            layout(width, 1) { placeable.place(0, 0) }
                        }
                    }
                }
            }
            return try {
                scene.render()
                val layouts = mutableListOf<TextLayoutResult>()
                scene.semanticsOwners.single().getAllSemanticsNodes(mergingEnabled = false).forEach { node ->
                    val _ = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                }
                layouts.single()
            } finally {
                scene.close()
            }
        }

        private fun boxesIn(characters: IntRange) = rooms.boxes.filterIndexed { index, _ -> line.pictures[index].position in characters }

        /** How much taller than its words [row] is for its pictures, where it has no chord. */
        fun pictureRoomOf(row: Int) = boxesIn(drawn.getLineStart(row) until drawn.getLineEnd(row)).extraRoom(fontSize, measurements.lyricsAscent)

        /** Among the words or over them, and taking its own room or none. */
        private fun Random.nextPicture(position: Int) = InlinePicture(
            position = position,
            isBeforeChords = nextBoolean(),
            dy = if (nextBoolean()) null else InlineLength.Points(nextInt(-30, 20).toDouble()),
            advance = if (nextInt(3) > 0) null else InlineLength.Points(0.0),
            size = InlinePicture.Size(width = nextInt(4, 80).toFloat(), height = nextInt(4, 60).toFloat()),
        )

        /** Any but raised and lowered words, which make their rows a little taller and set the next ones off by it. */
        private fun Random.nextFormatting(length: Int): Formatting {
            val start = nextInt(length)
            val style = (Formatting.Style.entries - Formatting.Style.SUPERSCRIPT - Formatting.Style.SUBSCRIPT).random(this)
            return Formatting(start = start, end = nextInt(start, length) + 1, style = style, color = if (style == Formatting.Style.COLOR) 0xCC3300 else null)
        }

        fun chordsOn(layout: TextLayoutResult): List<Rect> {
            val paint = ChordPaint(chordColor = Color.Black, annotationColor = Color.Black, litColor = Color.Black, written = emptyMap(), hasBackgrounds = false)
            var bounds = emptyList<Rect>()
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(ImageBitmap(1, 1)), Size(layout.size.width.toFloat(), layout.size.height.toFloat())) {
                bounds = drawChords(layout, line, names, liftedChord = null, paint = paint, litOf = { 0f }, alpha = 1f, changeLinesBottomInset = null)
            }
            return bounds
        }

        override fun toString() = "line $seed at $width, ${written.chords.joinToString { "${it.name} at ${it.position}" }}: ${written.text}"
    }

    private companion object {
        const val LINES = 1_000
        const val DRAWN_LINES = 200
        const val STROKES = 20
        const val LONG_WORD = 12
        const val ROUNDING = 2f
        val LATIN = listOf("a", "the", "river", "lanterns", "of", "morning", "jelly", "under", "quay")
        val HEBREW = listOf("שלום", "על", "הדרך", "לילה", "ירח", "של", "ארוכה")
        val CHORDS = listOf("A", "G", "F#m7", "Bbmaj7", "D/F#", "E", "C#m7b5")
        val UNSEEN = setOf(BREAK_OPPORTUNITY, PADDING, PADDING_MARK, '\u200E', '\u200F')
    }
}
