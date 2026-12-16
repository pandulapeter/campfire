/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

/**
 * This drawing with its note boxes ([NotationSystem.notes]) moved from [engraved], the text it was rendered from, to
 * [original], the text it was made of by dropping, adding, or rewriting whole lines (a part cut out, a title hidden):
 * each line of [engraved] is found as the next line of [original] equal to it, and a note keeps its column there. A
 * note on a line [original] does not hold is dropped.
 */
internal fun NotationDrawing.withNoteOffsetsMoved(engraved: String, original: String): NotationDrawing {
    if (engraved == original || systems.none { it.notes.isNotEmpty() }) return this
    val moved = offsetMoverOf(engraved, original)
    return NotationDrawing(
        systems = systems.map { system ->
            NotationSystem(
                width = system.width,
                height = system.height,
                shapes = system.shapes,
                glyphs = system.glyphs,
                texts = system.texts,
                bars = system.bars,
                notes = system.notes.mapNotNull { box -> moved(box.offset)?.let { box.copy(offset = it) } },
                staff = system.staff,
            )
        },
        chordNames = chordNames,
    )
}

/** Where each offset of [engraved] is in [original], as [withNoteOffsetsMoved] finds it; null where it is not there. */
internal fun offsetMoverOf(engraved: String, original: String): (Int) -> Int? {
    val engravedStarts = lineStartsOf(engraved)
    val originalStarts = lineStartsOf(original)
    val originalLines = original.split('\n')
    val linesByText = originalLines.withIndex().groupBy({ it.value }, { it.index })
    // Each line's next index in the original from [from] on, by a binary search of that text's lines, never a scan.
    fun nextOf(line: String, from: Int): Int? {
        val indices = linesByText[line] ?: return null
        return indices.getOrNull(indices.binarySearch(from).let { if (it >= 0) it else -it - 1 })
    }
    val engravedLines = engraved.split('\n')
    var next = 0
    // A line found further on than the line after it is one rewritten to read as a later one (a voice's `V:` line
    // without its name, as its next part's): it is left unmatched rather than skipping the lines between.
    val matched = engravedLines.mapIndexed { index, line ->
        val found = nextOf(line, next) ?: return@mapIndexed -1
        val following = engravedLines.getOrNull(index + 1)?.let { nextOf(it, next) }
        if (following != null && following < found) -1 else found.also { next = it + 1 }
    }
    return { offset ->
        val line = engravedStarts.binarySearch(offset).let { if (it >= 0) it else -it - 2 }
        val column = offset - engravedStarts.getOrElse(line) { 0 }
        matched.getOrNull(line)?.takeIf { it >= 0 }?.let { originalStarts[it] + column }
    }
}

private fun lineStartsOf(text: String): List<Int> = buildList {
    add(0)
    text.forEachIndexed { index, char -> if (char == '\n') add(index + 1) }
}
