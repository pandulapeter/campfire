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

import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProLine.Lyrics.Formatting
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import com.pandulapeter.campfire.presentation.ui.songLayout.LineWithPictureRooms
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import com.pandulapeter.campfire.presentation.ui.songLayout.padLyricsToFitChords
import com.pandulapeter.campfire.presentation.ui.songLayout.withPictureRooms
import com.pandulapeter.campfire.presentation.ui.songView.TabEngraving
import com.pandulapeter.campfire.presentation.ui.songView.chordChangeLineCenter
import com.pandulapeter.campfire.presentation.ui.songView.ChordPlace
import com.pandulapeter.campfire.presentation.ui.songView.chordPlacingOrder
import com.pandulapeter.campfire.presentation.ui.songView.chordStandsAtItsChange
import com.pandulapeter.campfire.presentation.ui.songView.chordedLyricsLift
import com.pandulapeter.campfire.presentation.ui.songView.hasChordChangeLine
import kotlin.math.ceil

/**
 * The rows of a line of lyrics with its chords, at most [capacity] tall each, laid out in its paragraph direction (its
 * lyric style's): a right-to-left row is drawn from the right edge of its column, and its chords are kept apart and
 * wrapped leftwards, an overflowing one starting the next chord line at the right edge. A row that mixes directions
 * takes its chords' places from the renderer's layout ([measureLyric]); one that reads one way only is measured by its
 * widths, which is all a left-to-right one ever needed.
 *
 * A right-to-left row is laid out again, up to [MAX_PADDING_PASSES] times, while a chord would have to move off the edge
 * it hangs from, past the column's right edge or into the chord before it: the padding fitted piece by piece cannot
 * tell where a layout that mixes directions draws each piece. The room missing is added as more marked padding where it
 * opens on the chord's side: before the chord's own piece, or for a chord hanging rightwards from a Latin word or a
 * number, before that run, which is drawn as a whole with its start at the right, or before the next chord's word where that
 * is in the run too. Every chord then stands on its letter, where the import finds it.
 */
internal class PrintLyricRows(
    private val options: PrintSettings,
    private val capacity: Float,
    private val measure: (String, PrintStyle) -> Float,
    private val measureLyric: PrintLyricMeasure?,
    private val areMarksShown: () -> Boolean,
) {
    fun rows(
        line: ChordProLine.Lyrics,
        lineWidth: Float,
        lyricStyle: PrintStyle,
        chordStyle: PrintStyle,
        annotationStyle: PrintStyle,
    ): PrintedLine {
        // A chord row's repeat counts and bar lines are read with its chords, so they go with them rather than with the comments.
        val visible = line.copy(
            chords = line.chords.filter { if (it.isAnnotation && !it.isMark) options.showComments else options.showChords },
            // Markup rather than a bold style, so that the text layer stays regular: a bold word that is a chord's name would be read back as one.
            formatting = if (options.showLyricsBold) line.formatting + Formatting(start = 0, end = line.text.length, style = Formatting.Style.BOLD) else line.formatting,
        )
        // Hiding a chord-only line must also remove the empty lyric row beneath it.
        if (line.chords.isNotEmpty() && visible.chords.isEmpty() && visible.text.isPrintBlank() && visible.pictures.isEmpty()) return PrintedLine(line, emptyList())
        val rooms = visible.withPictureRooms(em = lyricStyle.size, paddingWidth = measure(" ", lyricStyle.ofWords()), columnWidth = lineWidth, marksPadding = true)
        if (visible.chords.isEmpty()) return layOut(rooms.line, rooms, lineWidth, lyricStyle, chordStyle, annotationStyle, missingPadding = null)
        if (options.showChordsInline) {
            val inline = PrintInlineChords(rooms, isRightToLeft = lyricStyle.isRightToLeft)
            return layOut(inline.line, rooms, lineWidth, lyricStyle, chordStyle, annotationStyle, missingPadding = null, inline = inline)
        }
        val extraPadding = mutableMapOf<Int, Int>()
        repeat(if (lyricStyle.isRightToLeft) MAX_PADDING_PASSES else 0) {
            val missingPadding = mutableMapOf<Int, Int>()
            val printed = layOut(padded(rooms.line, lineWidth, lyricStyle, chordStyle, annotationStyle, extraPadding), rooms, lineWidth, lyricStyle, chordStyle, annotationStyle, missingPadding)
            if (missingPadding.isEmpty()) return printed
            missingPadding.forEach { (index, count) -> extraPadding[index] = (extraPadding[index] ?: 0) + count }
        }
        return layOut(padded(rooms.line, lineWidth, lyricStyle, chordStyle, annotationStyle, extraPadding), rooms, lineWidth, lyricStyle, chordStyle, annotationStyle, missingPadding = null)
    }

    /**
     * [visible] padded to fit its chords. A chord wider than the column is wrapped onto rows of its own, so the lyrics
     * under it are padded to a column at most, the gap after it with them, rather than to its full width.
     */
    private fun padded(
        visible: ChordProLine.Lyrics,
        lineWidth: Float,
        lyricStyle: PrintStyle,
        chordStyle: PrintStyle,
        annotationStyle: PrintStyle,
        extraPadding: Map<Int, Int>,
    ) = visible.padLyricsToFitChords(
        chordWidths = visible.chords.map { chord ->
            minOf(measure(chord.name, styleOf(chord, chordStyle, annotationStyle)), lineWidth - chordGapOf(lyricStyle) - measure(" ", lyricStyle.ofWords()))
        },
        gap = chordGapOf(lyricStyle),
        paddingWidth = measure(" ", lyricStyle.ofWords()),
        measureWidth = { measure(it, lyricStyle.ofWords()) },
        widestJoined = lineWidth,
        paragraphDirection = lyricStyle.direction ?: WritingDirection.LEFT_TO_RIGHT,
        marksPadding = true,
        extraPadding = extraPadding,
    )

    /** The style the words are measured in, bold where every one of them is. */
    private fun PrintStyle.ofWords() = copy(bold = options.showLyricsBold)

    /** The least room between two chords of a row over words in [lyricStyle]. */
    private fun chordGapOf(lyricStyle: PrintStyle) =
        measure(" ", lyricStyle).let { if (options.showChordBackgrounds) maxOf(it, printChordBackgroundGap(lyricStyle.size)) else it }

    /** The backgrounds of the chords' names among [parts], which are all that is set in [chordStyle]. */
    private fun backgroundsOf(parts: List<Part>, chordStyle: PrintStyle) = if (options.showChordBackgrounds) {
        parts.filter { it.style == chordStyle }.map { printChordBackground(it.x, it.y, width = measure(it.text, it.style), size = it.style.size) }
    } else {
        emptyList()
    }

    /**
     * The rows of [lyrics], the line of [rooms] padded, or with its chords written into it ([inline]). Where [missingPadding] is given, the first chord of each row that has
     * to move off its edge records there the padding it lacks, by the offset of that line's text it goes before.
     */
    private fun layOut(
        lyrics: ChordProLine.Lyrics,
        rooms: LineWithPictureRooms,
        lineWidth: Float,
        lyricStyle: PrintStyle,
        chordStyle: PrintStyle,
        annotationStyle: PrintStyle,
        missingPadding: MutableMap<Int, Int>?,
        inline: PrintInlineChords? = null,
    ): PrintedLine {
        val original = rooms.written
        val isRightToLeft = lyricStyle.isRightToLeft
        // The line spacing moves the chords' lines and the lyrics' alike, as on screen, so a chord keeps its place over its word.
        val spacing = LineSpacing.scaleOf(options.lineSpacing)
        val chordLineHeight = options.fontSize * 1.3f * spacing
        val distance = options.fontSize * ChordDistance.emsOf(options.chordDistance)
        val lift = chordedLyricsLift(lyrics.text, fontSize = options.fontSize.toFloat(), leading = chordLineHeight - options.fontSize * TEXT_HEIGHT)
        val wrappingStyle = lyrics.formatting.wrappingStyle(lyricStyle)
        val fragments = wrapPrintText(lyrics.text, lineWidth, unbroken = inline?.chordRanges.orEmpty()) { measure(it, wrappingStyle) }.readAsCutInPlace(lyricStyle.direction)
        var start = 0
        // One on a chord's name goes with it, whatever comments are printed beside it.
        val shownMarks = original.marks.filter { mark -> areMarksShown() && (!mark.isOnChord || options.showChords || original.chords.any { it.position == mark.position }) }
        val places = inline?.places ?: rooms.placesIn(WordPlaces(rooms.line.chords.map { it.position }, lyrics.chords.map { it.position }))
        val chordStarts = inline?.chordStarts.orEmpty()
        val marks = PrintLyricMarks(shownMarks, lyricStyle, places, chordStarts, measureLyric, measure)
        val rows = buildList {
            fragments.forEachIndexed { fragmentIndex, fragment ->
                val end = start + fragment.length
                val formatting = lyrics.formatting.clippedTo(start, fragment)
                val chordIndices = lyrics.chords.indices.filter { lyrics.chords[it].position >= start && (lyrics.chords[it].position < end || fragmentIndex == fragments.lastIndex) }
                val chords = chordIndices.map { lyrics.chords[it] }
                val pictures = PrintLinePictures(lyrics, rooms.boxes, start until end, isLast = fragmentIndex == fragments.lastIndex, lyricStyle)
                val offsets = chords.map { (it.position - start).coerceIn(0, fragment.length) } + pictures.offsets
                val isMeasured = measureLyric != null && (isRightToLeft || fragment.any { isStrongRtl(it.code) })
                val fragmentStart = start
                fun layoutOf(offsets: List<Int>) = if (measureLyric != null && isMeasured) {
                    measureLyric(fragment, lyricStyle, formatting, offsets)
                } else {
                    arithmeticLyricLayout(styledPieces(lyrics.formatting, fragmentStart, fragment, lyricStyle), fragment.length, offsets, isRightToLeft, measure)
                }
                val layout = layoutOf(offsets)
                val lyricX = if (isRightToLeft) lineWidth - layout.width else 0f
                // Chords anchored at the same character are kept beside each other; if the chord run is wider than the
                // column, extra chord-only rows keep every symbol readable.
                // A fragment of chords over nothing but padding is one row of chords, not chords over an empty lyric row;
                // a blank fragment without chords is an empty line the song asked for.
                val isChordsOnly = chords.isNotEmpty() && pictures.offsets.isEmpty() && fragment.isPrintBlank()
                val parts = mutableListOf<Part>()
                val nameTops = mutableMapOf<Int, Float>()
                var previousChordEdge = if (isRightToLeft) lineWidth else 0f
                var chordY = 0f
                var isMissingPaddingFound = false
                val changes = mutableListOf<PrintChordChange>()
                fun positionOf(index: Int) = rooms.line.chords[chordIndices[index]].position
                val places = chords.indices.map { ChordPlace(layout.anchors[it].x, layout.anchors[it].isRightToLeft) }
                val placingOrder = chordPlacingOrder(places, isLineRightToLeft = isRightToLeft)
                placingOrder.forEachIndexed { step, index ->
                    val chord = chords[index]
                    val anchor = layout.anchors[index]
                    val style = styleOf(chord, chordStyle, annotationStyle)
                    val chordWidth = measure(chord.name, style)
                    if (missingPadding != null && !isMissingPaddingFound && chordWidth < lineWidth) {
                        val wanted = lyricX + anchor.x - if (anchor.isRightToLeft) chordWidth else 0f
                        val overlap = wanted + chordWidth - minOf(previousChordEdge, lineWidth)
                        if (overlap > PADDING_TOLERANCE) {
                            isMissingPaddingFound = true
                            val before = if (anchor.isRightToLeft) {
                                positionOf(index)
                            } else {
                                // Of two chords over one run the later read stands to the right, so the room goes between the two.
                                val rowStart = rooms.line.text.rowStartOf(positionOf(index), row = lyrics.text.substring(start, chord.position))
                                val runStart = rooms.line.text.leftToRightRunStart(positionOf(index), rowStart)
                                placingOrder.getOrNull(step - 1)
                                    ?.takeIf { it > index && !layout.anchors[it].isRightToLeft && rooms.line.text.leftToRightRunStart(positionOf(it), rowStart) == runStart }
                                    ?.let(::positionOf) ?: runStart
                            }
                            missingPadding[before] = ceil(overlap / measure(" ", lyricStyle.ofWords())).toInt()
                        }
                    }
                    var x = printChordLeft(lyricX + anchor.x, chordWidth, lineWidth, previousChordEdge, anchor.isRightToLeft, isRightToLeft)
                        ?: run {
                            chordY += chordLineHeight
                            if (isRightToLeft) lineWidth - chordWidth else 0f
                        }
                    nameTops[original.chords[chordIndices[index]].position] = chordY
                    val names = wrapPrintText(chord.name, lineWidth) { measure(it, style) }
                    names.forEachIndexed { nameIndex, name ->
                        if (nameIndex > 0) {
                            chordY += chordLineHeight
                            x = if (isRightToLeft) lineWidth - measure(name, style) else 0f
                        } else if (isRightToLeft && names.size > 1) {
                            x = lineWidth - measure(name, style)
                        }
                        parts += Part(name, x = x, y = chordY, style = style)
                    }
                    if (options.showChordChangeLines && !isChordsOnly && hasChordChangeLine(lyrics, chord)) {
                        val wantedLeft = lyricX + anchor.x - if (anchor.isRightToLeft) chordWidth else 0f
                        val isAtChange = names.size == 1 && chordStandsAtItsChange(x, wantedLeft)
                        val top = when {
                            // From under the background, as on screen, whether or not the name was pushed along.
                            options.showChordBackgrounds -> chordY + printChordBackgroundBottom(style.size)
                            isAtChange -> chordY + style.size * (TabEngraving.ASCENT_PER_EM - TabEngraving.CAP_HEIGHT_PER_EM)
                            else -> null
                        }
                        changes += PrintChordChange(lyricX + anchor.x, anchor.isRightToLeft, top)
                    }
                    val lastWidth = if (names.size == 1) chordWidth else measure(names.last(), style)
                    previousChordEdge = if (isRightToLeft) x - chordGapOf(lyricStyle) else x + lastWidth + chordGapOf(lyricStyle)
                }
                // What the pictures of this fragment need over its words, whichever of its chord lines they reach into.
                val extraRoom = if (parts.isEmpty()) pictures.extraRoom() else pictures.extraRoom(distance, chordRow = chordLineHeight)
                val lyricY = extraRoom + if (parts.isEmpty()) 0f else chordY + chordLineHeight + distance - lift
                val unliftedLyricY = extraRoom + if (isChordsOnly || parts.isEmpty()) chordY else chordY + chordLineHeight + distance
                val images = pictures.images(layout, anchorsFrom = chords.size, lyricX = lyricX, lyricY = lyricY)
                chordStarts.forEach { (position, chordStart) -> if (chordStart in start until end) nameTops[position] = lyricY }
                // Words of nothing but padding under chords are not printed, and what was drawn there was drawn at the chords.
                marks.addFragment(fragment, start, formatting, x = lyricX, y = if (isChordsOnly) chordY else lyricY, names = nameTops)
                val backgrounds = if (inline != null && options.showChordBackgrounds) {
                    inline.backgroundsIn(start until end, lyricX, lyricY, lyricStyle.size, ::layoutOf)
                } else {
                    backgroundsOf(parts, chordStyle)
                }
                val hidden = if (inline != null && options.showChordBackgrounds) inline.hiddenIn(start until end) else emptyList()
                if (!isChordsOnly) parts += Part(fragment, x = lyricX, y = lyricY, style = lyricStyle, formatting = formatting, hidden = hidden)
                val rowHeight = unliftedLyricY + options.fontSize * 1.45f * spacing
                if (rowHeight <= capacity) {
                    marks.placeFragment(row = size, top = 0f)
                    add(Row(parts, rowHeight, rules = changes.map { it.rule(lyricTop = lyricY, lyricBottom = lyricY + lyricStyle.size * TEXT_HEIGHT) }, boxes = backgrounds, images = images))
                } else {
                    // A very long annotation can span a page by itself. Keep its final line with the lyrics while
                    // allowing its preceding lines to flow through the document.
                    val byLine = parts.groupBy { it.y }.entries.toList()
                    byLine.dropLast(2).forEach { (_, values) -> values.map { it.copy(y = 0f) }.let { line -> add(Row(line, chordLineHeight, boxes = backgroundsOf(line, chordStyle))) } }
                    val last = byLine.takeLast(2)
                    val top = last.first().key
                    marks.placeFragment(row = size, top = top)
                    val lastParts = last.flatMap { it.value }.map { it.copy(y = it.y - top) }
                    val lastBackgrounds = if (inline == null) backgroundsOf(lastParts, chordStyle) else backgrounds.map { it.copy(y = it.y - top) }
                    add(Row(lastParts, options.fontSize * 2.75f * spacing + distance + extraRoom, boxes = lastBackgrounds, images = images.map { it.copy(y = it.y - top) }))
                }
                start = end
            }
            marks.byRow().forEach { (row, pieces) -> set(row, get(row).copy(marks = pieces)) }
        }
        return PrintedLine(original, rows, marks)
    }
}

/**
 * Blank once the padding the chords add (no-break spaces, the zero-width break opportunities, and the direction marks
 * closing in a piece read against its line) is disregarded too.
 */
internal fun String.isPrintBlank() = all { it.isWhitespace() || it == ' ' || it == '​' || it == '‎' || it == '‏' || it == PADDING_MARK }

/**
 * Where in [this], a line before its padding, the first word of a row of the padded one stands, [row] being the padded
 * row up to the character at [offset] of the line.
 */
private fun String.rowStartOf(offset: Int, row: String): Int {
    var start = offset.coerceAtMost(length)
    repeat(row.count { it.isLetterOrDigit() }) {
        start = (start - 1 downTo 0).firstOrNull { this[it].isLetterOrDigit() } ?: return 0
    }
    while (start > 0 && !this[start - 1].isWhitespace()) start--
    return start
}

/**
 * Where the left-to-right run holding [offset] of a right-to-left line starts: at its first word after the last
 * right-to-left one, whatever words and numbers are between. A number no such letter leads is a run of its own, two of them
 * standing from the right, so it starts where its word does. A run that goes on from an earlier row starts at
 * [rowStart], where the row [offset] is on does.
 */
internal fun String.leftToRightRunStart(offset: Int, rowStart: Int = 0): Int {
    var start = offset.coerceAtMost(length)
    val lastRightToLeft = (start - 1 downTo rowStart).firstOrNull { isStrongRtl(this[it].code) } ?: (rowStart - 1)
    if (lastRightToLeft < rowStart && (0 until rowStart).lastOrNull { this[it].isLetter() }?.let { isStrongRtl(this[it].code) } == false) return rowStart
    (lastRightToLeft + 1..minOf(offset, lastIndex)).firstOrNull { this[it].isLetter() && !isStrongRtl(this[it].code) }?.let { start = it }
    while (start > 0 && !this[start - 1].isWhitespace() && !isStrongRtl(this[start - 1].code)) start--
    return start
}

/**
 * The style [chord] is set in: an annotation is an instruction rather than a chord, so it is set apart from the chords in
 * italics, but a chord row's mark stays upright, since a slanted `|:` reads as a slash.
 */
private fun styleOf(chord: ChordProLine.Lyrics.Chord, chordStyle: PrintStyle, annotationStyle: PrintStyle) = when {
    chord.isMark -> annotationStyle.copy(italic = false)
    chord.isAnnotation -> annotationStyle
    else -> chordStyle
}

/**
 * A chord whose change is marked with a line ([PrintSettings.showChordChangeLines]): hanging from [anchor] in its run's
 * direction, and standing at it from [top], the top of its name's capitals, where that does, else from the lyrics' top.
 */
private class PrintChordChange(val anchor: Float, val isRunRightToLeft: Boolean, val top: Float?) {

    /** The line beside the chord's start, as song details draws it ([chordChangeLineCenter]), down to [lyricBottom]. */
    fun rule(lyricTop: Float, lyricBottom: Float): PrintRule {
        val top = top ?: lyricTop
        val center = chordChangeLineCenter(anchor = anchor, lineWidth = CHANGE_LINE_POINTS, isRunRightToLeft = isRunRightToLeft)
        return PrintRule(x = center - CHANGE_LINE_POINTS / 2, y = top, width = CHANGE_LINE_POINTS, height = lyricBottom - top, gray = CHANGE_LINE_GRAY)
    }
}

/** How wide a chord change line is in points: as thin as on screen, where it is 1.5 dp, which prints as about 0.7 points. */
private const val CHANGE_LINE_POINTS = 0.7f

/** The gray of a chord change line: the black of the chords at three quarters of its strength, as on screen. */
private const val CHANGE_LINE_GRAY = 64

/** How far down a line of lyrics its text reaches, as a multiple of its size: the line height its font sets it in. */
private const val TEXT_HEIGHT = 1.2f

/** How many times a right-to-left row is laid out again for the room its chords still lack. */
private const val MAX_PADDING_PASSES = 6

/** How far, in points, a chord may stand off its edge: the import reads Campfire's own chords to within 0.75 points. */
private const val PADDING_TOLERANCE = 0.5f
