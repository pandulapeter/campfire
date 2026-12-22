/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.songView.SongPiece

/**
 * The page a song that scrolls in one column gives the audience, who read a page that stands still: [held], the lines on
 * it now, for as long as the line being played is among them and not the last.
 *
 * Once the reading reaches the last held line, or leaves them the other way, the page is the lines on the performer's
 * screen from the one being read on, so that line heads the next page and is never lost in the change. The column stops
 * moving with its end on the screen, before its last lines come up to where the reading is, so there the page is turned
 * as soon as the end is not on it.
 *
 * @param pieces Every line of the song, in order.
 * @param shown Those on the performer's screen.
 * @param readingLine Where the line being played is, in the coordinates of the pieces.
 */
internal fun scrolledAudiencePage(
    held: List<SongPiece>?,
    pieces: List<SongPiece>,
    shown: List<SongPiece>,
    readingLine: Int,
    isAtStart: Boolean,
    isAtEnd: Boolean,
): List<SongPiece> {
    if (shown.isEmpty()) return held.orEmpty()
    val read = if (isAtStart) shown.first() else shown.firstOrNull { it.end > readingLine } ?: shown.last()
    val next = shown.dropWhile { it isBefore read }
    if (held.isNullOrEmpty()) return next
    // Taken again from the layout there is now, whose lines a new text size moved but did not rename.
    val page = pieces.filter { !(it isBefore held.first()) && !(held.last() isBefore it) }
    if (page.isEmpty()) return next
    val isLeft = read isBefore page.first() || !(read isBefore page.last())
    val isEndMissing = isAtEnd && page.last() isBefore shown.last()
    return if (isLeft || isEndMissing) next else page
}

private infix fun SongPiece.isBefore(other: SongPiece) = compareValuesBy(this, other, { it.section }, { it.items.first }) < 0
