/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.style_plays_in
import com.pandulapeter.campfire.presentation.resources.style_plays_nowhere
import com.pandulapeter.campfire.presentation.resources.style_same_as
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.headNoteOf
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels

/**
 * A part of the song that plays a style, named as the Visual pane heads it: its [name], or, where it has none, its
 * [number] ("Section 2"), and the part a link to it takes the page to ([target], none where it is not on the page).
 */
internal data class StylePlayer(val name: String?, val number: Int, val target: PartJump?)

/**
 * The parts of [reading] that play the style named [styleName] (null: the automatic style), in the order the backing plays
 * them, each once, named as the page names them ([parts]): a grid by its own style line, else the song's, named by its
 * label, else the song section holding it ("Intro"), else its place among the grids; a lyric section by its own style,
 * else its grid's, else the song's (`songGridBackingOf`), named by its own title ("Verse 2"), never by the grid it is
 * played over, which a hidden grid's name would only repeat; a tab or a tune played at its place by the name a directive finds it
 * by, else its part's name, else its place on the page. The tabs are read for [tabs] and the tunes are [tunes], as the loop's are. A part heard twice (a repeat, a recalled chorus) and two
 * parts the page names alike are named once.
 */
internal fun stylePlayersOf(
    reading: BackingDraftReading,
    styleName: String?,
    builtIns: List<Pair<String, BackingStyle>>?,
    parts: SongChartParts,
    tabs: TabPlayer? = null,
    tunes: Map<Int, PlayableTune> = emptyMap(),
): List<StylePlayer> {
    val backing = songGridBackingOf(reading.song, reading.text, builtIns, tabs, tunes) ?: return emptyList()
    // Counted as the page counts them (`chordLaneOf`): a grid with no bar is no part of it.
    val grids = reading.gridSections.filter { it.bars.isNotEmpty() }.withIndex().associate { (index, section) ->
        section.environment to StylePlayer(
            name = section.label ?: parts.gridTitles[section.environment],
            number = index + 1,
            target = PartJump.Grid(index),
        )
    }
    val sung = reading.lyricSections.mapNotNull { lyric ->
        val ordinal = lyric.sungOver?.ordinal ?: return@mapNotNull null
        val part = parts.namedPartOf(lyric.section)
        ordinal to StylePlayer(name = part.title?.name, number = part.number, target = part.block?.let(PartJump::Lyrics))
    }.toMap()
    fun atPlace(name: String?, isLine: (ChordProLine) -> Boolean): StylePlayer? {
        val piece = reading.song.blocks.indexOfFirst { block -> block is ChordProBlock.Section && block.lines.any(isLine) }
        val part = parts.parts.indexOfFirst { piece in it.songBlock.pieces }.takeIf { it >= 0 } ?: return null
        val block = parts.parts[part].songBlock
        return StylePlayer(name = name ?: block.label ?: parts.titles[block.section]?.name, number = part + 1, target = PartJump.Lyrics(parts.parts[part].block))
    }
    return backing.heard
        .distinctBy { bar -> bar.sung?.let { "sung $it" } ?: "${bar.isTab} ${bar.isTune} ${bar.environment}" }
        .mapNotNull { bar ->
            val sungAt = bar.sung
            val at = bar.environment
            if (bar.isTab && sungAt == null) {
                atPlace(reading.tabNames[at]) { it is ChordProLine.Tab && it.environment == at }?.takeIf { backing.tabStyles[at]?.name == styleName }
            } else if (bar.isTune && sungAt == null) {
                atPlace(reading.tuneNames[at]) { it is ChordProLine.Verbatim && it.tune == at }?.takeIf { backing.tuneStyles[at]?.name == styleName }
            } else if (sungAt == null) {
                grids[bar.environment]?.takeIf { backing.styles[bar.environment]?.name == styleName }
            } else {
                sung[sungAt]?.takeIf { backing.styleOfSung(sungAt)?.name == styleName }
            }
        }
        .distinctBy { it.name ?: "\u0000${it.number}" }
}

/**
 * The name of the built-in [style] is the same as but for its own name, or null where it is none's or named as that one is.
 * Read off the styles themselves, since a song's file writes a style in full and never says what it was started from; so it
 * is no longer named once a step of the style is edited.
 */
internal fun builtInSameAs(style: BackingStyle?, builtIns: List<Pair<String, BackingStyle>>?): String? {
    val edited = style?.normalized() ?: return null
    return builtIns?.firstOrNull { (_, builtIn) -> builtIn.copy(name = edited.name).normalized() == edited }?.second?.normalized()?.name?.takeIf { it != edited.name }
}

/**
 * The line under the style controls of the side panel and the style sheet saying where the [style] plays ([stylePlayersOf]), each
 * part's name a link to it, or that no part plays it (the head's Default style says whether it is the song's), and which
 * built-in it is the same as ([builtInSameAs]), so that one just picked for the song's "Main style" is seen to be taken.
 */
@Composable
internal fun stylePlaysNoteOf(
    reading: BackingDraftReading,
    style: BackingStyle?,
    builtIns: List<Pair<String, BackingStyle>>?,
    session: BackingSession,
): HeadNote {
    val labels = rememberDefaultSectionLabels()
    // The page's parts, so that the note names them as the page heads them and links to them.
    val parts = remember(reading, labels) {
        songChartPartsOf(reading.blocks, chordLaneOf(reading, tabs = null), reading.lyricSections, reading.song, labels, emptyList(), emptyMap())
    }
    val tabs = session.tabs
    val tunes = session.tunes
    val styleName = style?.name
    val sameAs = remember(style, builtIns) { builtInSameAs(style, builtIns) }?.let { textResource(Res.string.style_same_as, it) }
    val players = remember(reading, styleName, builtIns, parts, tabs, tunes) { stylePlayersOf(reading, styleName, builtIns, parts, tabs, tunes) }
    val named = players.map { (it.name ?: stringResource(Res.string.backing_section_untitled, it.number)) to it.target }
    val names = named.map { it.first }.joinIsolated(listSeparator())
    val plays = if (players.isEmpty()) stringResource(Res.string.style_plays_nowhere) else textResource(Res.string.style_plays_in, names)
    return headNoteOf(
        text = if (sameAs == null) plays else listOf(plays, sameAs).joinIsolated(" · "),
        named = named.mapNotNull { (name, target) -> target?.let { name to it } },
    )
}
