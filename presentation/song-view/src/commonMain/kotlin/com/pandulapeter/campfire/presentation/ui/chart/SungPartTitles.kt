/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER
import com.pandulapeter.campfire.presentation.ui.songLayout.header
import com.pandulapeter.campfire.presentation.ui.songLayout.withNumberedSections
import com.pandulapeter.campfire.presentation.ui.songView.model.shortenedForDescription

/**
 * What a lyric section's row is named by: the heading the song view gives it ([name]: its label, else its kind, numbered
 * where the song has more than one), or, for an unnamed paragraph, which has none, its first sung words ([firstLyric]).
 */
@Immutable
data class SungPartTitle(val name: String?, val firstLyric: String?)

/**
 * The title of each of [lyrics] (a section of [song], by [LyricSection.section]), numbered as the song view numbers
 * sections with [labels] asking for numbers, whatever the reader's own setting: a chart lists every part, and "Verse"
 * four times would say nothing.
 */
fun sungPartTitlesOf(song: ChordProSong, lyrics: List<LyricSection>, labels: DefaultSectionLabels): Map<Int, SungPartTitle> {
    val blocks = song.blocks.withNumberedSections(labels.copy(shouldNumberSections = true))
    return lyrics.filterNot { it.isRecall }.mapNotNull { lyric ->
        val section = blocks.getOrNull(lyric.block) as? ChordProBlock.Section ?: return@mapNotNull null
        val name = section.header(labels).takeUnless { it == UNNAMED_SECTION_HEADER }
        val firstLyric = section.lines.firstNotNullOfOrNull { line -> (line as? ChordProLine.Lyrics)?.text?.trim()?.takeIf { it.isNotEmpty() } }
        lyric.section to SungPartTitle(name = name, firstLyric = firstLyric?.let(::shortenedForDescription))
    }.toMap()
}
