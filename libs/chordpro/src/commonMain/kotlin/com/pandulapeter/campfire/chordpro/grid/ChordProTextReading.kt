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
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup
import com.pandulapeter.campfire.chordpro.syntax.SongReading
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
import com.pandulapeter.campfire.chordpro.tabs.UNTUNED_TAB_READER

/**
 * One [text] split, scanned, and parsed once, each the first time it is asked, for whatever asks several things of it: its
 * parts ([ChordProSongBlocks.blocksOf]), what they are sung over ([ChordProSungSections]), its grids
 * ([ChordProGridSections]), and their timings ([ChordProBlockTimings], [ChordProSectionTimings]). Each of those reads a
 * text given alone by a reading of its own, so that there is one way to read a text, shared or not.
 */
public class ChordProTextReading(public val text: String) {

    /** The song [text] reads as, in the app's chord notation ([ChordProParser.parse]), its blocks those of [songAsWritten]. */
    public val song: ChordProSong by lazy { ChordProNotation.normalized(songAsWritten, ChordNotation.STANDARD) }

    /** The parts of [text] as it writes them ([ChordProSongBlocks.blocksOf]). */
    public val blocks: List<SongBlock> by lazy { ChordProSongBlocks.readBlocks(this) }

    internal val lines: List<String> by lazy { ChordProLines.splitLines(text) }

    /** The lines as the song reads them, each written over several being one ([ChordProLineScanner.read]). */
    internal val scanned: List<ChordProLineScanner.ScannedLine> by lazy { ChordProLineScanner.read(lines).toList() }

    internal val bodyStart: Int by lazy { ChordProHeaderLayout.bodyStartIndex(lines) }

    private val written: SongReading by lazy { ChordProParser.readAsWritten(text, scanned = scanned.asSequence()) }

    /** The song with its chords named as the file names them, for a writer: names of another notation are read by the whole text. */
    internal val songAsWritten: ChordProSong get() = written.song

    internal val groups: List<SectionGroup> get() = written.groups

    /** The first section of the chorus each recall repeats, by block index ([SongReading.recalledFrom]). */
    internal val recalledFrom: Map<Int, Int> get() = written.recalledFrom

    internal val gridSpans: List<GridEnvironmentSpan> by lazy { GridEnvironmentSpan.spansOf(scanned) }

    internal val finder: GridFinder by lazy { GridFinder(song) }

    /** The grid the section [index] of [groups] plays, by its environment, or null where it plays none. */
    internal fun played(index: Int): Int? = groups[index].sungOver?.let { finder.of(it) }?.environment

    /** Every tab of the song, its bars and named chords read with no tuning (never its notes), by its environment. */
    internal val tabsByEnvironment by lazy {
        if (finder.tabNames.isEmpty()) emptyMap() else ChordProTabPlayback.tabsOf(song, UNTUNED_TAB_READER).associateBy { it.environment }
    }
}
