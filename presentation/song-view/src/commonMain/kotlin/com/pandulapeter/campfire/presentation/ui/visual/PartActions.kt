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

/**
 * What the part at [place] asks of the pane's host: these actions, the lines they are handed and answer being the part's
 * own ([PartPlace]).
 */
internal fun VisualSongActions.ofPart(place: PartPlace) = VisualSongActions(
    onPartClicked = onPartClicked,
    onPartDragged = onPartDragged,
    onItemClicked = { onItemClicked(place.textOf(it)) },
    lines = lines.ofPart(place),
    onBarClicked = onBarClicked,
    onBarAdded = onBarAdded,
    onSectionClicked = onSectionClicked,
    onSuggestionTaken = onSuggestionTaken,
    onBackingAdded = onBackingAdded,
    adding = adding,
    barsOfferedTo = barsOfferedTo,
)

private fun VisualLineActions.ofPart(place: PartPlace) = VisualLineActions(
    onChordClicked = { onChordClicked(place.textOf(it)) },
    onChordMoved = { line, bracket, position -> onChordMoved(place.textLineOf(line), bracket, position) },
    onMarkMoved = { line, mark, position -> onMarkMoved(place.textLineOf(line), mark, position) },
    onChordRemoved = { line, bracket -> onChordRemoved(place.textLineOf(line), bracket) },
    onWordsEdited = { line, edit, merge -> onWordsEdited(place.textLineOf(line), edit, merge)?.let(place::ownLineOf) },
    onLineJoined = { onLineJoined(place.textLineOf(it))?.let(place::ownLineOf) },
    onLinesAdded = { pending, lines, merge -> onLinesAdded(place.textOf(pending), lines, merge)?.let(place::ownLineOf) },
    onLineRemoved = { line, merge -> onLineRemoved(line, merge)?.let(place::ownOf) },
    typed = typed.ofPart(place),
    onLyricsPasted = { pending, text -> onLyricsPasted(place.textOf(pending), text) },
    items = items.ofPart(place),
)

private fun VisualTypedLineActions.ofPart(place: PartPlace) = VisualTypedLineActions(
    onChordOpened = { onChordOpened(place.textOf(it)) },
    onSectionSplit = { line, environment, label -> onSectionSplit(line, environment, label)?.let(place::ownLineOf) },
    onNoteAdded = onNoteAdded,
    onChangeAdded = onChangeAdded,
    onLineDeleted = onLineDeleted,
    onLineDuplicated = { onLineDuplicated(it)?.let(place::ownLineOf) },
    onLineMoved = { line, isUp -> onLineMoved(line, isUp)?.let(place::ownLineOf) },
    onLineFormatted = { line, format, start, end -> onLineFormatted(place.textLineOf(line), format, start, end)?.let(place::ownLineOf) },
    lineAcross = { line, isUp -> lineAcross(place.textLineOf(line), isUp)?.let(place::ownLineOf) },
)

private fun VisualItemActions.ofPart(place: PartPlace) = VisualItemActions(
    sourceOf = { sourceOf(place.textOf(it)) },
    onEdited = { line, previous, edit, run -> onEdited(place.textLineOf(line), previous, edit, run) },
    onMoved = { lines, isUp -> onMoved(place.textOf(lines), isUp)?.let(place::ownLineOf) },
    canMove = { lines, isUp -> canMove(place.textOf(lines), isUp) },
    onRemoved = { onRemoved(place.textOf(it)) },
)
