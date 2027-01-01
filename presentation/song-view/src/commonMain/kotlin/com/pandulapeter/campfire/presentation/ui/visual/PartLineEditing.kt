/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/** What is typed into in a part of the Visual pane, in its own lines ([PartPlace]), each as [VisualLineEditing] names it. */
@Immutable
internal data class TypedInPart(val line: Int?, val pending: PendingLine?, val source: Int?)

/**
 * These parts ([written] as the text writes them), the one [editing] types into told what is typed in it and no other, so
 * that typing starting, ending, or moving on draws again the part it leaves and the one it goes to alone.
 */
internal fun List<VisualPart>.typedInto(written: List<SongPart>, editing: VisualLineEditing): List<VisualPart> {
    val line = editing.line ?: editing.source
    val pending = editing.pending
    if (line == null && pending == null) return this
    val index = indexOfFirst { part -> if (line != null) written[part.block].songBlock.holds(line) else part.block == pending?.block }
    if (index < 0) return this
    val place = PartPlace(this[index].block) { written }
    val typed = TypedInPart(line = editing.line?.let(place::ownLineOf), pending = pending?.let(place::ownOf), source = editing.source?.let(place::ownLineOf))
    return toMutableList().also { it[index] = it[index].copy(typed = typed) }
}

/**
 * The [song]'s typing as the part at [place] takes part in it, its lines the part's own ([PartPlace]): which of them is
 * typed into, if any, as the part was last drawn with ([readTyped]).
 */
@Stable
internal class PartLineEditing(private val song: VisualLineEditing, private val place: PartPlace, private val readTyped: () -> TypedInPart?) {

    val line get() = readTyped()?.line

    val pending get() = readTyped()?.pending

    val source get() = readTyped()?.source

    val sourceLineCount get() = song.sourceLineCount

    /** The part's own line typed into now, which what was last drawn may not know yet. */
    val lineNow get() = song.line?.let(place::ownLineOf)

    /** The line not yet written that is typed into now, its place the part's own, which what was last drawn may not know yet. */
    val pendingNow get() = song.pending?.let(place::ownOf)

    val session get() = song.session

    val caret get() = song.caret

    val caretChords get() = song.caretChords

    val pictures get() = song.pictures

    /** Whether an item is typed as written, in this part or any other. */
    val isAnyItemTyped get() = song.source != null

    /** The text's line the part's own line [line] is now, for what names it past the part (a picture written after it). */
    fun textLineOf(line: Int) = place.textLineOf(line)

    fun start(line: Int, caret: Int, caretChords: Int? = null) = song.start(place.textLineOf(line), caret, caretChords)

    fun startSource(line: Int, lineCount: Int) = song.startSource(place.textLineOf(line), lineCount)

    fun sourceTyped(lineCount: Int) {
        song.sourceLineCount = lineCount
    }

    fun startPending(pending: PendingLine) = song.startPending(place.textOf(pending))

    /** Has the field typed into write what it still has to ([VisualLineEditing.onLeaving]), before typing goes on in another line. */
    fun leaving() {
        song.onLeaving?.invoke()
    }

    fun onLeaving(write: (() -> Unit)?) {
        song.onLeaving = write
    }

    fun end(session: Int) = song.end(session)

    fun typedAhead(words: String) = song.typedAhead(words)

    fun takeTypedAhead() = song.takeTypedAhead()

    fun pendingTyped(words: String, written: List<String>, write: (place: PendingLine, lines: List<String>) -> Int?) =
        song.pendingTyped(words, written) { pending, lines -> write(place.ownOf(pending), lines)?.let(place::textLineOf) }

    fun pendingJoined(above: SongBlockLine?) = song.pendingJoined(above?.copy(line = place.textLineOf(above.line)))

    fun lineEmptied(remove: () -> PendingLine?) = song.lineEmptied { remove()?.let(place::textOf) }
}
