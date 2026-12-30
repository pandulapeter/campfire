/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind

/**
 * About how many rows of text the [folded] keys hide of [section], a chorded line being two unless its
 * chords stand among its words ([areChordsInline]): what is folded away is not
 * composed, so there is nothing to measure it by. A run is counted once, by its first slot, as the rows it takes where
 * it does not wrap.
 */
internal fun hiddenRowsOf(section: RenderSection, folded: Set<String>, areChordsInline: Boolean): Int {
    if (section !is RenderSection.Lines || folded.isEmpty()) return 0
    val isSectionFolded = section.foldKey in folded
    return section.sectionItems.sumOf { item ->
        when (item) {
            is SectionItem.Inline -> if (isSectionFolded) 1 else 0
            is SectionItem.Line -> if (isSectionFolded) rowsOf(item.line, areChordsInline) else 0
            is SectionItem.RunSlot -> when {
                item.slot > 0 || !isSectionFolded && item.runFoldKey !in folded -> 0
                // The bars of a grid stand in cells about as tall as a chorded line.
                item.kind == FoldableKind.GRID -> item.run.size * 2
                else -> item.run.size
            }
        }
    }
}

private fun rowsOf(line: ChordProLine, areChordsInline: Boolean) =
    if (!areChordsInline && line is ChordProLine.Lyrics && line.chords.isNotEmpty() && line.text.isNotBlank()) 2 else 1
