/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * Whether the line is one of a grid its start line hides (`x_campfire_hidden`): a progression the lyric sections sung over
 * it borrow their bars from, not a part of the song, so it is never drawn (the screen, the editor's preview, the PDF),
 * though the backing still reads it from the song as built.
 */
internal val ChordProLine.isHiddenGrid get() = this is ChordProLine.Grid && isHidden

/**
 * Whether the sections of a group of [joinCutSections] hold nothing but hidden grids ([isHiddenGrid]) and blank lines:
 * such a section goes with its heading, which would otherwise head nothing the reader can see.
 */
internal fun List<ChordProBlock>.isOnlyHiddenGrids(): Boolean {
    val lines = filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
    return lines.any { it.isHiddenGrid } && lines.all { it.isHiddenGrid || it.isEmptyLine() }
}

private fun ChordProLine.isEmptyLine() = this == ChordProLine.Blank || (this is ChordProLine.Lyrics && text.isBlank() && chords.isEmpty())
