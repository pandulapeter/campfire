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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.LocalDrawnLine
import com.pandulapeter.campfire.presentation.ui.drawing.LocalSongDrawing
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/** [content], the line of lyrics that is the [item]-th of [section], known as the written line it is while the song is drawn on. */
@Composable
internal fun DrawnOnLine(section: RenderSection.Lines, item: Int, content: @Composable () -> Unit) {
    val drawing = LocalSongDrawing.current
    val writtenLine = remember(drawing, section, item) { drawing?.writtenLinesOf(section)?.get(item) }
    // Provided to a line nobody draws on too, or every line would be composed afresh as drawing starts and ends.
    CompositionLocalProvider(LocalDrawnLine provides writtenLine, content = content)
}

/**
 * The page's lines of lyrics are matched to the written ones by their words, in order, since lyrics-only mode leaves out
 * those that were only chords.
 */
internal fun SongDrawing.writtenLinesOf(section: RenderSection.Lines): Map<Int, Int> {
    val written = section.block?.let(::lyricLinesFrom).orEmpty()
    var next = 0
    return buildMap {
        section.sectionItems.forEachIndexed { index, item ->
            val lyrics = (item as? SectionItem.Line)?.line as? ChordProLine.Lyrics ?: return@forEachIndexed
            val found = (next until written.size).firstOrNull { written[it].lyrics?.text == lyrics.text } ?: return@forEachIndexed
            put(index, written[found].line)
            next = found + 1
        }
    }
}
