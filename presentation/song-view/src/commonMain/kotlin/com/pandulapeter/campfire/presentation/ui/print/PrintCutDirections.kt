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
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING_MARK
import com.pandulapeter.campfire.presentation.ui.songLayout.bidiMarkFor

/**
 * [this], the pieces [wrapPrintText] cut a line of a paragraph laid out in [direction] into, each marked to read as it does
 * within the whole line. The page lays every piece out as a paragraph of its own, where what the cut parted it from no
 * longer has a say in its order:
 *
 * - A piece closes the isolates it leaves open, and the next one opens them again, a first-strong one in the direction the
 *   whole of its text gave it.
 * - The punctuation or the number at a cut between two words of a run read against the paragraph ("hello, world" in a
 *   Hebrew line) is closed into the run by a mark, or it would move to the run's other side. The mark goes before the
 *   spaces a piece ends in, which the end of a line keeps at its edge.
 * - In a text of no [direction] of its own ([directionFrom]), a later piece opens with a mark of the whole line's where its
 *   own first letter says otherwise.
 *
 * Only for a line whose offsets nothing points into, since the marks are characters; any other takes [readAsCutInPlace].
 */
internal fun List<String>.readAsCut(direction: WritingDirection?): List<String> {
    if (size < 2) return this
    val line = joinToString("")
    val lineDirection = direction ?: line.directionFrom(0)
    val open = mutableListOf<WritingDirection>()
    var start = 0
    return mapIndexed { index, piece ->
        val opening = open.joinToString("") { it.isolate.toString() }
        val markBefore = getOrNull(index - 1)?.let { markBetween(it, piece, open.lastOrNull() ?: lineDirection) }
        piece.forEachIndexed { offset, character ->
            when (character) {
                LEFT_TO_RIGHT_ISOLATE -> open += WritingDirection.LEFT_TO_RIGHT
                RIGHT_TO_LEFT_ISOLATE -> open += WritingDirection.RIGHT_TO_LEFT
                FIRST_STRONG_ISOLATE -> open += line.directionFrom(start + offset + 1)
                POP_ISOLATE -> open.removeLastOrNull()
            }
        }
        start += piece.length
        val markAfter = getOrNull(index + 1)?.let { markBetween(piece, it, open.lastOrNull() ?: lineDirection) }
        val words = piece.trimEnd()
        buildString {
            if (direction == null && index > 0) bidiMarkFor(lineDirection, (opening + piece).directionFrom(0))?.let(::append)
            append(opening)
            if (piece.firstOrNull()?.isLetter() == false) markBefore?.let(::append)
            append(words)
            if (words.lastOrNull()?.isLetter() == false) markAfter?.let(::append)
            append(piece.substring(words.length))
            repeat(open.size) { append(POP_ISOLATE) }
        }
    }
}

/**
 * [readAsCut] for a line chords, pictures, or spans point into, whose every character has to keep its offset: the mark takes
 * the place of the space (or the zero-width one) the line is cut at, which the end of a line does not show, and that place
 * goes over to the next piece where that is the one to open with the mark. One place holds one mark, so where a piece
 * ends in punctuation, a quote or a dash opening the next has none, and the mark goes after the room a chord's word is
 * moved along by, which has to stay out of the run. The isolates are left alone, a song's own texts having none.
 */
internal fun List<String>.readAsCutInPlace(direction: WritingDirection?): List<String> {
    if (size < 2) return this
    val lineDirection = direction ?: joinToString("").directionFrom(0)
    val pieces = toMutableList()
    for (index in 0 until lastIndex) {
        val before = pieces[index]
        val after = pieces[index + 1]
        val words = before.trimEnd(' ', '\u200B')
        if (words.isEmpty() || words.length == before.length) continue
        val mark = markBetween(before, after, lineDirection) ?: continue
        if (!words.last().isLetter()) {
            pieces[index] = words + mark + before.substring(words.length + 1)
        } else {
            val room = after.chordRoom()
            if (after.getOrNull(room.length)?.isLetter() != false) continue
            pieces[index] = before.dropLast(1)
            pieces[index + 1] = room + mark + after.substring(room.length)
        }
    }
    return pieces
}

/** The padding a chord's word is moved along by, where [this] opens with it: a picture's room, closed by a mark, is none. */
private fun String.chordRoom(): String {
    if (!startsWith(PADDING_MARK)) return ""
    val end = (1 until length).firstOrNull { this[it] != PADDING } ?: length
    return if (getOrNull(end) == PADDING_MARK) "" else take(end)
}

/** [this], a text somebody else wrote, set apart in its own direction where it holds letters read from the right, for a line around it. */
internal fun String.setApart() = if (any { isStrongRtl(it.code) }) "$FIRST_STRONG_ISOLATE$this$POP_ISOLATE" else this

/**
 * The mark that keeps the punctuation or the number at the cut between [before] and [after] in the run it stands in, null where the two
 * sides of the cut are not one run or [direction] is the run's own. A number after the cut reads with the word before it.
 */
private fun markBetween(before: String, after: String, direction: WritingDirection): Char? {
    val run = before.lastOrNull { it.isLetter() }?.let(::directionOf) ?: return null
    val next = after.firstOrNull { it.isLetterOrDigit() } ?: return null
    return if (next.isLetter() && directionOf(next) != run) null else bidiMarkFor(run, direction)
}

/**
 * The direction the text from [start] on is laid out in where it has none of its own: its first letter's, an isolate inside
 * it having no say and the end of the one it is in ending it, or from the left where it has none.
 */
internal fun String.directionFrom(start: Int): WritingDirection {
    var depth = 0
    for (index in start until length) {
        val character = this[index]
        when {
            character in ISOLATES -> depth++
            character == POP_ISOLATE -> if (depth == 0) return WritingDirection.LEFT_TO_RIGHT else depth--
            depth == 0 && character.isLetter() -> return directionOf(character)
        }
    }
    return WritingDirection.LEFT_TO_RIGHT
}

private fun directionOf(letter: Char) = if (isStrongRtl(letter.code)) WritingDirection.RIGHT_TO_LEFT else WritingDirection.LEFT_TO_RIGHT

private val WritingDirection.isolate get() = if (this == WritingDirection.RIGHT_TO_LEFT) RIGHT_TO_LEFT_ISOLATE else LEFT_TO_RIGHT_ISOLATE

internal const val LEFT_TO_RIGHT_ISOLATE = '\u2066'
internal const val RIGHT_TO_LEFT_ISOLATE = '\u2067'
private const val FIRST_STRONG_ISOLATE = '\u2068'
internal const val POP_ISOLATE = '\u2069'
private val ISOLATES = LEFT_TO_RIGHT_ISOLATE..FIRST_STRONG_ISOLATE
