/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.UNTUNED_TAB_READER

/**
 * A text parsed once for what its sections are sung over ([ChordProSungSections], [BackingPlan]), with its sections as the
 * file writes each once.
 */
internal class SungReading(text: String) {

    /** The song with its chords named as the file names them, for a writer: names of another notation are read by the whole text. */
    val songAsWritten: ChordProSong

    /** The song in the app's chord notation, its blocks those of [songAsWritten]. */
    val song: ChordProSong
    val groups: List<SectionGroup>

    /** The first section of the chorus each recall repeats, by block index ([com.pandulapeter.campfire.chordpro.syntax.SongReading.recalledFrom]). */
    val recalledFrom: Map<Int, Int>
    val finder by lazy { GridFinder(song) }

    /** Every tab of the song, its bars and named chords read with no tuning (never its notes), by its environment. */
    val tabsByEnvironment by lazy {
        if (finder.tabNames.isEmpty()) emptyMap() else ChordProTabPlayback.tabsOf(song, UNTUNED_TAB_READER).associateBy { it.environment }
    }

    init {
        val reading = ChordProParser.readAsWritten(text)
        songAsWritten = reading.song
        song = ChordProNotation.normalized(reading.song, ChordNotation.STANDARD)
        groups = reading.groups
        recalledFrom = reading.recalledFrom
    }

    /** The grid the section [index] of [groups] plays, by its environment, or null where it plays none. */
    fun played(index: Int) = groups[index].sungOver?.let { finder.of(it) }?.environment
}
