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

import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import com.pandulapeter.campfire.presentation.ui.songView.model.sectionChunkStarts

/**
 * The rows of a song read across the columns, in the coordinates of whatever scrolls it: where a scroll comes to rest
 * on each ([restingOffsets], ascending - the bottom edge of the divider above the row, so that the divider itself is
 * just out of view, or the row's own top where it has no divider) and where each one's content ends ([bottoms], one per
 * resting offset, above whatever empty space follows it). None at all where the song is not read in rows.
 *
 * [stepOffsets] are where Page Up / Page Down and the buttons at the end of the screen step to, ascending: the resting
 * offsets of a song that scrolls in rows, and just above every section of any other ([isSteppedByRow] telling the two
 * apart), the first one at the top of the song either way, so that a song opens on its first stop. None before the song
 * has been laid out. Each stop is also named by the index of the section it starts with ([stepSections], one per stop), which is
 * what it is still called once a new layout has flowed the sections into different rows or columns (see `stepping.ReadingAnchor`).
 *
 * [lineTops] are where the pieces a single column is made of start - every section, and within one the chunks it may be
 * cut into, which start between two of its lines (see [sectionChunkStarts]) - so that a step that pages through what
 * does not fit the screen can bring a line to the top of it rather than half of one. [lineBottoms] are where each of
 * those pieces ends and [lineSections] the section each belongs to, which together name a line in terms another layout
 * of the song still has (see `stepping.LineAnchor`). [playedLines] are how many lines each of them takes a moment to play
 * (see `SongUnits.playedLineCount`), which is what a song that scrolls by itself is timed by (see `autoScroll.AutoScrollTrack`).
 *
 * [timingSections] are the sections that change the tempo or the time signature the song is played in from there on,
 * ascending, each a line where it stands. A change written before the song's first line is reported at section 0, since
 * it is in force from the start.
 *
 * A song turned a column at a time is scrolled sideways ([isAcross]): its stops are where its columns start, counted
 * from the song's start edge, which is the right one where it [readsLeftwards], and it has no rows and no lines.
 *
 * [pieces] are every chunk of the song wherever it is placed, in every way it is read, which is what tells the lines on
 * the screen apart from the rest (see `stepping.piecesOnScreen`). [gridLines] say which of the song's sections and items
 * draws each grid line ([gridLinePlacesOf]), by which the line a backing plays is found among them ([pieceOfGridLine]), and
 * [sungLines] each line of a lyric section sung over a grid ([sungLinePlacesOf], [pieceOfSungLine]), and [tabSystems] each
 * system of a tab ([tabRunPlacesOf], [pieceOfTabSystem]), and [tunes] each ABC tune's staff systems ([tunePlacesOf],
 * [pieceOfTuneNotes]). [tabLayout] is asked which lines of a tab are drawn where ([tabLinesAt]). [sections] are the
 * sections laid out, which a piece's [SongPiece.section] counts, and which name the song's text each was read from.
 * [roomUnder] is what of the screen under the song belongs to the step buttons ([StepButtonRoom.atBottom]), nothing for one read whole,
 * which is what [isReadWhole] says of a song that would have left the buttons room.
 */
data class SongRows(
    val restingOffsets: List<Int> = emptyList(),
    val bottoms: List<Int> = emptyList(),
    val stepOffsets: List<Int> = emptyList(),
    val stepSections: List<Int> = emptyList(),
    val isSteppedByRow: Boolean = false,
    val lineTops: List<Int> = emptyList(),
    val lineBottoms: List<Int> = emptyList(),
    val lineSections: List<Int> = emptyList(),
    val playedLines: List<Int> = emptyList(),
    val timingSections: List<Int> = emptyList(),
    val isAcross: Boolean = false,
    val readsLeftwards: Boolean = false,
    val pieces: List<SongPiece> = emptyList(),
    val gridLines: Map<GridLineKey, GridLinePlace> = emptyMap(),
    val sungLines: Map<SungLine, List<GridLinePlace>> = emptyMap(),
    val tabSystems: Map<TabSystemKey, GridLinePlace> = emptyMap(),
    val tunes: Map<String, TunePlaces> = emptyMap(),
    val tabLayout: TabLayout = TabLayout(),
    val sections: List<RenderSection> = emptyList(),
    val roomUnder: Int = 0,
    val isReadWhole: Boolean = false,
) {
    /** These rows of a song that leaves the step buttons [atEnd] beside it and [atBottom] under it where it [isInset]. */
    fun besideButtons(isInset: Boolean, atEnd: Int, atBottom: Int) = copy(roomUnder = if (isInset) atBottom else 0, isReadWhole = !isInset && atEnd + atBottom > 0)

    /**
     * These rows in the coordinates of a scroll that holds [topPadding] above them: everything that much further down,
     * except a stop at or above their top, which is rested on at the top of the scroll. The padding is read with the first
     * row or section rather than scrolled past on the way to it, so the song opens on its first stop. A strip scrolls
     * sideways, past none of it.
     */
    fun belowPadding(topPadding: Int) = if (isAcross) this else copy(
        restingOffsets = restingOffsets.map { if (it <= 0) 0 else it + topPadding },
        bottoms = bottoms.map { it + topPadding },
        stepOffsets = stepOffsets.map { if (it <= 0) 0 else it + topPadding },
        lineTops = lineTops.map { it + topPadding },
        lineBottoms = lineBottoms.map { it + topPadding },
        pieces = pieces.map { it.copy(start = it.start + topPadding, end = it.end + topPadding) },
    )

    /**
     * How far a scroll at [scroll] has taken the song past the top of the row it is in - the distance from the last
     * resting offset at or above it - which is how far the top edge's fade has anything of that row to fade. A row
     * rested on starts right under the top of the viewport, and fading it there would cover its first line; what is
     * above a row is the empty space after the one before it, which has nothing in it to fade. Where the song is not
     * read in rows, it is the scroll itself.
     */
    fun scrolledIntoRow(scroll: Int) = scroll - (restingOffsets.lastOrNull { it <= scroll } ?: 0)

    /**
     * The piece drawing the grid line [line] of the grid [environment], or its section's first where no piece holds its
     * item (a folded run); null where no section draws it.
     */
    fun pieceOfGridLine(environment: Int, line: Int): SongPiece? = gridLines[GridLineKey(environment, line)]?.let(::pieceAt)

    /**
     * The piece drawing the lyric line [line] sung over a grid in the [occurrence]-th play of its section (a recalled
     * chorus is its second), or the first place where it has no such play; a line the page leaves out (lyrics-only mode
     * drops a line of chords alone) is followed by the nearest one before it. Null where no section draws any.
     */
    fun pieceOfSungLine(line: SungLine, occurrence: Int): SongPiece? = placeOfSungLine(line, occurrence)?.let(::pieceAt)

    /** The section and the item of it that [pieceOfSungLine] finds the piece of, which may hold other lines too. */
    fun placeOfSungLine(line: SungLine, occurrence: Int): GridLinePlace? {
        val places = (line.line downTo 0).firstNotNullOfOrNull { sungLines[SungLine(line.ordinal, it)] } ?: return null
        return places.getOrNull(occurrence) ?: places.first()
    }

    /** The piece drawing the system [key] of a tab, or its section's first where no piece holds it; null where none draws it. */
    fun pieceOfTabSystem(key: TabSystemKey): SongPiece? = tabSystems[key]?.let(::pieceAt)

    /**
     * The lines of its run that each slot of the tab whose first slot is at [place] draws some of, by their index in the
     * run; none for anything else.
     */
    fun tabLinesAt(place: GridLinePlace): List<Set<Int>> = tabLayout.linesAt(place, rows = this)

    /**
     * The piece drawing the staff system of the tune written as [tune] (trimmed) that holds the first of [notes] it draws,
     * or the tune's first while it is drawn as its text; null where no section draws the tune, or its staff none of
     * [notes] (a part not drawn, a bar of rests).
     */
    fun pieceOfTuneNotes(tune: String, notes: Set<Int>): SongPiece? = placeOfTuneNotes(tune, notes)?.let(::pieceAt)

    /** The section and the item of it that [pieceOfTuneNotes] finds the piece of. */
    fun placeOfTuneNotes(tune: String, notes: Set<Int>): GridLinePlace? {
        val places = tunes[tune] ?: return null
        if (places.notes.isEmpty()) return places.first
        return notes.sorted().firstNotNullOfOrNull(places.notes::get)
    }

    /** The piece drawing the item of [place], or its section's first where no piece holds the item (a folded run). */
    private fun pieceAt(place: GridLinePlace) =
        pieces.firstOrNull { it.section == place.section && place.item in it.items } ?: pieces.firstOrNull { it.section == place.section }

    /**
     * How many of the [sections] stand before the song's own: the card offering it a backing, which comes and goes with
     * what the reader switches, so a place in the song that is to outlive a new layout is counted without it.
     */
    val offeredSectionCount get() = if (sections.firstOrNull() is RenderSection.BackingOffer) 1 else 0

    /** Whether the three lists that describe the pieces of a single column describe the same pieces. */
    val hasLines get() = lineTops.isNotEmpty() && lineBottoms.size == lineTops.size && lineSections.size == lineTops.size
}
