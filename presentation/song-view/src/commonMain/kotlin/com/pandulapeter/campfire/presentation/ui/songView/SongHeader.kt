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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged

/**
 * What a screen puts over a song's first line ([SongLyrics]' `header`), scrolled away with it: not a part of the song, so
 * the grid is searched, the pages counted, and the sections keyed as without it, and the song is as many steps long. It
 * only moves the song down, which [rows] is told of.
 */
@Composable
internal fun SongHeader(
    rows: RowsBelowHeader,
    header: (@Composable () -> Unit)?,
) = Box(modifier = Modifier.onSizeChanged { rows.onHeaderHeight(it.height) }) {
    header?.invoke()
}

/**
 * The song's rows as its layout places them, handed on ([onRowsPlaced]) as far down as the header above the layout is
 * tall ([SongRows.belowPadding]: the first stop stays the top, so the header is read with the song's first screen), and
 * handed on again as the header's height changes, since the layout under it is then moved without being placed anew.
 */
internal class RowsBelowHeader(private val onRowsPlaced: () -> (SongRows) -> Unit) {
    private var headerHeight = 0
    private var placed: SongRows? = null

    fun onRowsPlaced(rows: SongRows) {
        placed = rows
        onRowsPlaced()(rows.belowPadding(headerHeight))
    }

    fun onHeaderHeight(height: Int) {
        if (height == headerHeight) return
        headerHeight = height
        placed?.let { onRowsPlaced()(it.belowPadding(height)) }
    }
}

/** The [RowsBelowHeader] handing its rows to [onRowsPlaced]. */
@Composable
internal fun rememberRowsBelowHeader(onRowsPlaced: (SongRows) -> Unit): RowsBelowHeader {
    val latest by rememberUpdatedState(onRowsPlaced)
    return remember { RowsBelowHeader { latest } }
}

/**
 * Whether a tune's first rendering lands in this composition ([arrival], `SongNotations.arrival`, new since the last
 * one), which lays the song out anew without narrating it (see [SectionGlides]).
 */
@Composable
internal fun rememberIsNotationArriving(arrival: Any?): Boolean {
    val seen = remember { SeenArrival() }
    val isArriving = arrival != null && arrival !== seen.value
    SideEffect { seen.value = arrival }
    return isArriving
}

/** The tunes' arrival (`SongNotations.arrival`) [SongLyrics] was last composed with. Not a state. */
private class SeenArrival(var value: Any? = null)
