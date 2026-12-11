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
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.groove_plays_in
import com.pandulapeter.campfire.presentation.resources.groove_plays_nowhere
import com.pandulapeter.campfire.presentation.resources.groove_songs_plays_in
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.headNoteOf

/**
 * A part of the song that plays a groove, named as the Visual pane heads it: its [name], or, where it has none, its
 * [number] ("Section 2"), and the part a link to it takes the page to ([target], none where it is not on the page).
 */
internal data class GroovePlayer(val name: String?, val number: Int, val target: PartJump?)

/**
 * The parts of [reading] that play the groove named [groove] (null: the automatic style), in the order the backing plays
 * them, each once, named as the page names them ([parts]): a grid by its own groove line, else the song's, named by its
 * label, else the song section holding it ("Intro"), else its place among the grids; a lyric section by its own groove,
 * else its grid's, else the song's (`songGridBackingOf`), named by its own title ("Verse 2"), never by the grid it is
 * played over, which a hidden grid's name would only repeat. A part heard twice (a repeat, a recalled chorus) and two
 * parts the page names alike are named once.
 */
internal fun groovePlayersOf(
    reading: BackingDraftReading,
    groove: String?,
    builtIns: List<Pair<String, BackingStyle>>?,
    parts: SongChartParts,
): List<GroovePlayer> {
    val backing = songGridBackingOf(reading.song, reading.text, builtIns) ?: return emptyList()
    val grids = ChordProGridSections.sectionsOf(reading.text).withIndex().associate { (index, section) ->
        section.environment to GroovePlayer(
            name = section.label ?: parts.gridTitles[section.environment],
            number = index + 1,
            target = PartJump.Grid(index),
        )
    }
    val sung = reading.lyricSections.mapNotNull { lyric ->
        val ordinal = lyric.sungOver?.ordinal ?: return@mapNotNull null
        ordinal to GroovePlayer(
            name = parts.titles[lyric.section]?.name,
            number = parts.numberOf(lyric.section),
            target = parts.blockOf(lyric.section)?.let(PartJump::Lyrics),
        )
    }.toMap()
    return backing.heard
        .distinctBy { bar -> bar.sung?.let { "sung $it" } ?: "grid ${bar.environment}" }
        .mapNotNull { bar ->
            val sungAt = bar.sung
            if (sungAt == null) {
                grids[bar.environment]?.takeIf { backing.grooves[bar.environment]?.name == groove }
            } else {
                sung[sungAt]?.takeIf { backing.grooveOfSung(sungAt)?.name == groove }
            }
        }
        .distinctBy { it.name ?: "\u0000${it.number}" }
}

/**
 * The line under the side panel's groove controls saying where the groove named [groove] plays ([groovePlayersOf]), each
 * part's name a link to it, and whether it is the song's ("Song's groove · plays in Intro"), or that no part plays it.
 */
@Composable
internal fun groovePlaysNoteOf(
    reading: BackingDraftReading,
    groove: String?,
    builtIns: List<Pair<String, BackingStyle>>?,
    parts: SongChartParts,
): HeadNote {
    val players = remember(reading, groove, builtIns, parts) { groovePlayersOf(reading, groove, builtIns, parts) }
    val isSongs = groove == reading.style?.name
    val named = players.map { (it.name ?: stringResource(Res.string.backing_section_untitled, it.number)) to it.target }
    val names = named.map { it.first }.joinIsolated(", ")
    return when {
        players.isEmpty() -> HeadNote(stringResource(if (isSongs) Res.string.backing_songs_groove else Res.string.groove_plays_nowhere))
        else -> headNoteOf(
            text = textResource(if (isSongs) Res.string.groove_songs_plays_in else Res.string.groove_plays_in, names),
            named = named.mapNotNull { (name, target) -> target?.let { name to it } },
        )
    }
}
