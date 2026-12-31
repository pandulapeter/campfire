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
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songLayout.UNNAMED_SECTION_HEADER
import com.pandulapeter.campfire.presentation.ui.songLayout.header
import com.pandulapeter.campfire.presentation.ui.songLayout.withNumber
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

/**
 * The title of every part of [song] among [blocks] written as a section, by [SongBlock.section], as the song view heads it: what names
 * one holding no words to sing (an intro that is a tab), which [sungPartTitlesOf] has no lyrics to name. None for one the
 * song view heads by nothing.
 */
fun wordlessPartTitlesOf(song: ChordProSong, blocks: List<SongBlock>, labels: DefaultSectionLabels): Map<Int, SungPartTitle> {
    val numbered = song.blocks.withNumberedSections(labels.copy(shouldNumberSections = true))
    return buildMap {
        blocks.forEach { block ->
            val number = block.section ?: return@forEach
            val section = block.pieces.firstOrNull()?.let(numbered::getOrNull) as? ChordProBlock.Section ?: return@forEach
            section.header(labels).takeUnless { it == UNNAMED_SECTION_HEADER }?.let { put(number, SungPartTitle(name = it, firstLyric = null)) }
        }
    }
}

/**
 * The name of each grid of [song] (by environment) that writes no label of its own: the first in a song section is named as
 * the song view heads that section ([labels], numbered as [sungPartTitlesOf] numbers), an unlabelled `{start_of_grid}` inside
 * `{start_of_intro}` is "Intro" there as it is in song details. Only the first unlabelled grid of a section takes its
 * name, as only that one is found by it (`ChordProSungSections.gridNamesOf`), so one section never names two grids. Any other
 * unlabelled grid is what song details heads one standing alone as, "Grid", numbered where there are several of them, past
 * every name another grid has. A section keeps its name for its grid even where another grid is labelled so.
 */
fun gridTitlesOf(song: ChordProSong, labels: DefaultSectionLabels): Map<Int, String> {
    val titles = mutableMapOf<Int, String>()
    // A section a comment cut in two is one section: a grid in its rest is its second, not a first of its own.
    var hasNamedOne = false
    val unnamed = mutableSetOf<Int>()
    val names = mutableSetOf<String>()
    song.blocks.withNumberedSections(labels.copy(shouldNumberSections = true)).forEach { block ->
        val section = block as? ChordProBlock.Section ?: return@forEach
        if (!section.isContinuation) hasNamedOne = false
        val name = section.header(labels).takeUnless { it == UNNAMED_SECTION_HEADER || section.type == SectionType.Paragraph }
        section.lines.forEach { line ->
            (line as? ChordProLine.Grid)?.label?.let(names::add)
            if (line !is ChordProLine.Grid || line.label != null || line.environment in titles || line.environment in unnamed) return@forEach
            if (name == null || hasNamedOne) {
                unnamed += line.environment
            } else {
                titles[line.environment] = name
                hasNamedOne = true
            }
        }
    }
    names += titles.values
    val free = if (unnamed.size == 1 && labels.grid !in names) {
        sequenceOf(labels.grid)
    } else {
        generateSequence(1) { it + 1 }.map(labels.grid::withNumber).filter { it !in names }
    }
    unnamed.zip(free.take(unnamed.size).toList()).forEach { (environment, name) -> titles[environment] = name }
    return titles
}
