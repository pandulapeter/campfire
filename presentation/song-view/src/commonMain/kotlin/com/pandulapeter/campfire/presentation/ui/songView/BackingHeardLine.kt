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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/** The line a song's backing plays, as the page follows it ([pieceOf]). */
@Immutable
sealed interface BackingHeardLine {

    /** A grid line heard where its grid is written. */
    @Immutable
    data class Grid(val key: GridLineKey) : BackingHeardLine

    /** A system of a tab, in the song or looping alone. */
    @Immutable
    data class Tab(val key: TabSystemKey) : BackingHeardLine

    /** A line of a lyric section sung over a grid, in the [occurrence]-th play of the section (`SungHeard`). */
    @Immutable
    data class Sung(val line: SungLine, val occurrence: Int) : BackingHeardLine

    /**
     * A bar of the ABC tune written as [tune] (its text, trimmed), heard at the tune's place, its [notes] where the tune
     * writes them (`TuneNote.offset`): the staff system drawing them is followed. Not a [GridBacking]'s own
     * ([heardLine]): song details hands it beside the backing (`rememberTuneHeard`).
     */
    @Immutable
    data class Tune(val tune: String, val notes: Set<Int>) : BackingHeardLine
}

/** The line this backing plays now, or null while none is: read from its state, so a reader of it follows the beats. */
fun GridBacking.heardLine(): BackingHeardLine? = litBar()?.let { BackingHeardLine.Grid(GridLineKey(it.environment, it.line)) }
    ?: heardTab()?.let { BackingHeardLine.Tab(TabSystemKey(it.environment, it.system)) }
    ?: heardSung()?.let { BackingHeardLine.Sung(SungLine(it.sung, it.line), it.occurrence) }

/**
 * The piece drawing [line] ([SongRows.pieceOfGridLine], [SongRows.pieceOfTabSystem], [SongRows.pieceOfSungLine],
 * [SongRows.pieceOfTuneNotes]), or null where none does.
 */
fun SongRows.pieceOf(line: BackingHeardLine): SongPiece? = when (line) {
    is BackingHeardLine.Grid -> pieceOfGridLine(line.key.environment, line.key.line)
    is BackingHeardLine.Tab -> pieceOfTabSystem(line.key)
    is BackingHeardLine.Sung -> pieceOfSungLine(line.line, line.occurrence)
    is BackingHeardLine.Tune -> pieceOfTuneNotes(line.tune, line.notes)
}

/** The section and the item of it drawing [line], or null where none does: more than [pieceOf] says of a section laid out whole. */
fun SongRows.placeOf(line: BackingHeardLine): GridLinePlace? = when (line) {
    is BackingHeardLine.Grid -> gridLines[line.key]
    is BackingHeardLine.Tab -> tabSystems[line.key]
    is BackingHeardLine.Sung -> placeOfSungLine(line.line, line.occurrence)
    is BackingHeardLine.Tune -> placeOfTuneNotes(line.tune, line.notes)
}
