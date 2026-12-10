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
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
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

/** A part of the song that plays a groove: its [label], or, a grid having none, its [number] among the song's grids. */
internal data class GroovePlayer(val label: String?, val number: Int)

/**
 * The parts of [reading] that play the groove named [groove] (null: the automatic style), in the order the backing plays
 * them, each once: a grid by its own groove line, else the song's groove; a lyric section by its own, else its grid's,
 * else the song's (`songGridBackingOf`). A hidden grid is named by the lyric sections that play it.
 */
internal fun groovePlayersOf(reading: BackingDraftReading, groove: String?, builtIns: List<Pair<String, BackingStyle>>?): List<GroovePlayer> {
    val backing = songGridBackingOf(reading.song, reading.text, builtIns) ?: return emptyList()
    val grids = ChordProGridSections.sectionsOf(reading.text).withIndex().associate { (index, section) -> section.environment to GroovePlayer(section.label, index + 1) }
    val sung = ChordProSungSections.sectionsOf(reading.text).mapNotNull { section ->
        section.sungOver?.let { it.ordinal to GroovePlayer(section.label ?: it.name, number = 0) }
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
        .distinct()
}

/**
 * The line under the song editor's groove chips saying where the groove named [groove] plays ([groovePlayersOf]), and
 * whether it is the song's ("Song's groove · plays in Intro"), or that no part plays it.
 */
@Composable
internal fun groovePlaysNoteOf(reading: BackingDraftReading, groove: String?, builtIns: List<Pair<String, BackingStyle>>?): String {
    val players = remember(reading, groove, builtIns) { groovePlayersOf(reading, groove, builtIns) }
    val isSongs = groove == reading.style?.name
    val names = players.map { it.label ?: stringResource(Res.string.backing_section_untitled, it.number) }.joinIsolated(", ")
    return when {
        players.isEmpty() -> stringResource(if (isSongs) Res.string.backing_songs_groove else Res.string.groove_plays_nowhere)
        isSongs -> textResource(Res.string.groove_songs_plays_in, names)
        else -> textResource(Res.string.groove_plays_in, names)
    }
}
