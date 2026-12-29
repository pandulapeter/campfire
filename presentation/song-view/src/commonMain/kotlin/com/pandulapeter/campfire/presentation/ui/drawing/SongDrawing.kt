/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.drawing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.concurrent.Volatile

/**
 * The song [text] while the reader draws on it, its lines named by [readerText], the same text as the page shows it (the
 * parts for other instruments blanked, every line where it was): every stroke on it, by the written line it stands above (a
 * line of lyrics, or the start of a tab, a grid, or notation), changed here at once and written into the song's file only as
 * [applyTo] says once the reader is done, so that no stroke waits for the song to be read and laid out again.
 */
@Stable
class SongDrawing(private val text: String, readerText: String) {

    /** What a finger draws with: a tool of the file's, or the eraser. */
    enum class Tool { PEN, HIGHLIGHTER, ERASER }

    var tool by mutableStateOf(Tool.PEN)
    var color by mutableStateOf(LyricMark.Color.RED)

    private val lyricLines: Map<Int, List<SongBlockLine>> = ChordProLyricMarks.lyricLinesOf(readerText)
    private val linesBelow by lazy(LazyThreadSafetyMode.NONE) { ChordProLyricMarks.lyricLinesBelow(lyricLines) }
    private val runs: Map<DrawnRun, Int> = ChordProLyricMarks.drawnRunsOf(readerText)
    private val original = ChordProLyricMarks.marksIn(readerText).let { there -> (lyricLines.values.flatten().map { it.line } + runs.values).associateWith { there[it].orEmpty() } }
    private var marks by mutableStateOf(original)
    private val before = mutableStateListOf<Map<Int, List<LyricMark>>>()
    private val undone = mutableStateListOf<Map<Int, List<LyricMark>>>()

    /** The strokes as the reader last chose to keep them ([keep]), the file's own before. */
    private var kept by mutableStateOf(original)

    /** The text as [applyTo] last gave it, null before it is asked. */
    private var written by mutableStateOf<String?>(null)
    private var shown = text

    /** The strokes as [applyTo] last wrote them, the file's own before it is asked. */
    private var writtenMarks by mutableStateOf(original)

    /** Every line whose strokes were changed here, and every stroke it had here, one taken out since too. */
    @Volatile
    private var known = emptyMap<Int, Set<LyricMark>>()

    /** Every stroke of the file's that was written as taken out, which an undo since has to write back. */
    @Volatile
    private var writtenOut = emptySet<Pair<Int, LyricMark>>()

    /** The stroke under the finger, in the coordinates it is drawn in. */
    internal val stroke = mutableStateListOf<Offset>()
    internal val lines = MarkedLines()

    /** Whether the stroke under the finger is a straight line, of which only the end follows the finger. */
    private var isStraight = false

    /** Whether a pen has drawn, after which a finger on the page is the hand holding it. */
    internal var isDrawnByPen = false
        private set

    /** Whether what is under the finger takes strokes out, picked in the bar or a pen turned over. */
    internal var isErasing = false
        private set

    /** Where the eraser was last, and whether it took anything since it was put down. */
    private var erasedFrom: Offset? = null
    private var hasErased = false

    val canUndo get() = before.isNotEmpty()
    val canRedo get() = undone.isNotEmpty()

    /** Whether there is any stroke to take out. */
    val hasMarks get() = marks.values.any { it.isNotEmpty() }

    /** Whether leaving now without asking would keep or lose something the reader has not said they want kept or lost. */
    val isUnsaved get() = marks != kept

    /** Whether the file has other strokes than these: one written before says so even once they are the first ones again. */
    val isChanged get() = marks != original || written != null

    /** Whether there is a stroke drawn or taken out since these were last written. */
    val isLeftUnwritten get() = marks != writtenMarks

    /** Whether the song has anything to draw on. */
    val canDraw get() = original.isNotEmpty()

    /** The lines of lyrics from the top-level block [block] on, as far as its section goes. */
    internal fun lyricLinesFrom(block: Int): List<SongBlockLine> = lyricLines[block].orEmpty()

    /** The line of lyrics [count] below [line] in its section, its last one past its end. */
    internal fun lineBelow(line: Int, count: Int): Int = linesBelow[line]?.let { it[minOf(count, it.lastIndex)] } ?: line

    /** How many lines of lyrics below [first] its section has [last], null where it is not below it. */
    internal fun linesBetween(first: Int, last: Int): Int? = linesBelow[first]?.indexOf(last)?.takeIf { it > 0 }

    /** The start line of [run], null for one the text has not. */
    internal fun lineOf(run: DrawnRun): Int? = runs[run]

    internal fun marksOn(line: Int) = marks[line].orEmpty()

    internal fun beginStroke(isPen: Boolean, isErasing: Boolean) {
        dropStroke()
        if (isPen) isDrawnByPen = true
        this.isErasing = isErasing || tool == Tool.ERASER
        erasedFrom = null
        hasErased = false
    }

    /** Gives the stroke under the finger up. */
    internal fun dropStroke() {
        stroke.clear()
        isStraight = false
    }

    /** The stroke under the finger goes on to [point]. */
    internal fun drawTo(point: Offset) {
        if (isStraight) stroke[stroke.lastIndex] = levelled(stroke.first(), point) else stroke += point
    }

    /** Makes the stroke under the finger, held still over lyrics of [fontSize] pixels, a straight line where it nearly is one. */
    internal fun straighten(fontSize: Float) {
        if (isErasing || isStraight) return
        val ends = straightened(stroke.toList(), fontSize) ?: return
        stroke.clear()
        stroke += ends
        isStraight = true
    }

    /**
     * Ends the stroke under the finger, drawn over the page at [surface], as one of what it is nearest; false where the
     * page shows nothing to draw on.
     */
    internal fun endStroke(surface: LayoutCoordinates): Boolean {
        if (isErasing) return true
        val points = stroke.toList()
        dropStroke()
        return add(if (tool == Tool.HIGHLIGHTER) LyricMark.Tool.HIGHLIGHTER else LyricMark.Tool.PEN) { lines.markOf(points, it, color, surface) }
    }

    internal fun add(tool: LyricMark.Tool, markOf: (LyricMark.Tool) -> Pair<Int, LyricMark>?): Boolean {
        val (line, mark) = markOf(tool) ?: return false
        change(marks + (line to marksOn(line) + mark))
        return true
    }

    /**
     * Takes out every stroke passing under the way from where the eraser was to [point] of the page at [surface], which a fast
     * one leaps over.
     */
    internal fun eraseTo(point: Offset, surface: LayoutCoordinates) {
        val from = erasedFrom ?: point
        val steps = ((point - from).getDistance() / lines.eraserStep).toInt() + 1
        for (step in 1..steps) erase(lines.marksAt(from + (point - from) * (step.toFloat() / steps), surface, ::marksOn))
        erasedFrom = point
    }

    /** Takes [taken] out, by line; one undo step for each touch that takes any. */
    internal fun erase(taken: Map<Int, List<LyricMark>>) {
        if (taken.isEmpty()) return
        val left = marks + taken.map { (line, marks) -> line to marksOn(line) - marks.toSet() }
        known += taken.keys.associateWith { line -> known[line].orEmpty() + marksOn(line) }
        if (hasErased) marks = left else change(left)
        hasErased = true
    }

    fun undo() {
        val last = before.removeLastOrNull() ?: return
        undone += marks
        marks = last
    }

    fun redo() {
        val next = undone.removeLastOrNull() ?: return
        before += marks
        marks = next
    }

    /** Takes every stroke out, as one step to undo. */
    fun clear() {
        if (hasMarks) change(marks.mapValues { emptyList() })
    }

    /** The strokes as they are now, by the line each is on. */
    val strokes: Map<Int, List<LyricMark>> get() = marks

    /** Says that the [strokes] are to stay as they are, or were once, which [revert] goes back to from then on. */
    fun keep(strokes: Map<Int, List<LyricMark>> = marks) {
        kept = strokes
    }

    /** Gives up what was drawn and taken out since the strokes were last [keep]t; the file, where it was written meanwhile, is put right by [applyTo]. */
    fun revert() {
        marks = kept
        before.clear()
        undone.clear()
    }

    /**
     * [current], the song's text now, with the strokes as they are left here. Where it is another than the one drawn on, they
     * go on the lines they were drawn on, and what was drawn there meanwhile elsewhere stays beside them.
     */
    fun applyTo(current: String): String = merged(current) { line, taken -> writtenOut += taken.map { line to it } }.also {
        written = it
        writtenMarks = marks
    }

    /** What [applyTo] would give, for a copy kept beside the file: nothing here takes it for written. Asked from any thread. */
    fun drawnOver(current: String): String = merged(current) { _, _ -> }

    private fun merged(current: String, onTakenOut: (line: Int, taken: Set<LyricMark>) -> Unit): String {
        // Read before what is known of them, which is then never less than they are.
        val marks = marks
        val knownByLine = known
        return ChordProLyricMarks.withMarksMoved(text, current, knownByLine.keys) { line, there, moved ->
            val here = marks[line].orEmpty()
            val known = knownByLine[line].orEmpty()
            onTakenOut(line, known - here.toSet())
            // The notes of a tab edited meanwhile are counted again there, and a program that does not know to leaves its strokes' numbers.
            val stay = here.flatMapTo(HashSet()) { listOf(it, moved(it)) }
            val gone = known.flatMapTo(HashSet()) { listOf(it, moved(it)) } - stay
            there.filter { it !in gone } + here.filter { it !in there && moved(it) !in there && (it !in original[line].orEmpty() || line to it in writtenOut) }.map(moved)
        }
    }

    /** Whether [current] is what the page shows these strokes over: the text it [showed] last, or what they were last written into. */
    fun isOf(current: String?) = current == shown || current == written

    /**
     * The song's text is now [current]. Once it is the one the strokes were written into, the one before it is another song's
     * to the drawing: coming back, it is a change made elsewhere, with no such strokes.
     */
    fun showed(current: String?) {
        if (current != null && current == written) shown = current
    }

    /** Whether the song's text [current] lacks what was drawn, still being written or failed to be. */
    fun isUnwrittenIn(current: String) = isChanged && isOf(current) && current != written

    private fun change(changed: Map<Int, List<LyricMark>>) {
        before += marks
        undone.clear()
        known += changed.filter { (line, strokes) -> strokes != marksOn(line) }.mapValues { (line, strokes) -> known[line].orEmpty() + marksOn(line) + strokes }
        marks = changed
    }
}
