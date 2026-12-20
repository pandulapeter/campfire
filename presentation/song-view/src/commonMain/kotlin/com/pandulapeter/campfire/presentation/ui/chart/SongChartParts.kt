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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SungSuggestion
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels

/**
 * The editor's Visual pane's song: its [parts] in order ([songPartsOf]), what names each section ([titles], by
 * [LyricSection.section], one of no words, a tab's, among them), what names each unlabelled grid where the song section holding it is named ([gridTitles], by
 * environment, [gridTitlesOf]), the lyric sections sung over each grid ([sungOver], their [LyricSection.section]s in the
 * song's order, by the grid's environment), which a hidden grid's head names, the one-press [suggestions] above the
 * parts, and the name a directive finds each grid by ([gridNames], `ChordProSungSections.gridNamesOf`), which the bars a
 * part's Add backing offers are written by, and the name each ABC tune is found by ([tuneNames],
 * `ChordProSungSections.tuneNamesOf`), which a lyric section sung over one names, and the tempo and time signature each
 * block plays in ([blockTimings], by its index, `ChordProBlockTimings.timingsOf`), by which the gap over a part
 * offers a change; empty where nothing reads them.
 */
@Immutable
data class SongChartParts(
    val parts: List<SongPart>,
    val titles: Map<Int, SungPartTitle>,
    val gridTitles: Map<Int, String>,
    val sungOver: Map<Int, List<Int>>,
    val suggestions: List<SungSuggestion>,
    val gridNames: Map<Int, String>,
    val tuneNames: Map<Int, String> = emptyMap(),
    val blockTimings: List<GridSectionTiming> = emptyList(),
) {

    /** Where each lyric section is written among [parts], by its [LyricSection.section]: never where it is recalled. */
    private val placeOfSection: Map<Int, Int> by lazy {
        buildMap {
            parts.forEachIndexed { place, part ->
                val lyric = (part as? SongPart.Lyrics)?.lyric
                if (lyric != null && !lyric.isRecall && lyric.section !in this) put(lyric.section, place)
            }
        }
    }

    /** The lyric section [section] as another part of the song names it and links to it. */
    fun namedPartOf(section: Int): NamedPart {
        val place = placeOfSection[section]
        return NamedPart(title = titles[section], number = (place ?: -1) + 1, block = place?.let { parts[it].block })
    }
}

/**
 * The parts of a song of [blocks] and [lyrics] on [lane], named as [song]'s sections are named with [labels]; [suggestions]
 * and [gridNames] are empty where nothing is offered.
 */
fun songChartPartsOf(
    blocks: List<SongBlock>,
    lane: ChordLane?,
    lyrics: List<LyricSection>,
    song: ChordProSong,
    labels: DefaultSectionLabels,
    suggestions: List<SungSuggestion>,
    gridNames: Map<Int, String>,
    tuneNames: Map<Int, String> = emptyMap(),
) = SongChartParts(
    parts = songPartsOf(blocks, lane, lyrics),
    titles = wordlessPartTitlesOf(song, blocks, labels) + sungPartTitlesOf(song, lyrics, labels),
    gridTitles = gridTitlesOf(song, labels),
    sungOver = lyrics.filter { it.grid != null }.groupBy({ it.grid!! }, { it.section }).mapValues { (_, sections) -> sections.distinct() },
    suggestions = suggestions,
    gridNames = gridNames,
    tuneNames = tuneNames,
)

/**
 * A lyric section as it and the parts naming it call it ([SongChartParts.namedPartOf]): its [title], the [number] of its
 * place among the parts, counted from 1, which names one the song names nothing, and the [block] it is written as, null
 * where the song writes it nowhere.
 */
@Immutable
data class NamedPart(val title: SungPartTitle?, val number: Int, val block: Int?)

/** What the row of the lyric section [part] is called: its name, else its first words, else its place. */
@Composable
fun sungPartTitleOf(part: NamedPart): String = part.title?.let { it.name ?: it.firstLyric } ?: stringResource(Res.string.backing_section_untitled, part.number)

/**
 * What a grid made for the lyric section [part] is named (Add backing): its name, else its place, never its first words,
 * which make a poor name to sing over.
 */
@Composable
fun sungPartLabelOf(part: NamedPart): String = part.title?.name ?: stringResource(Res.string.backing_section_untitled, part.number)
