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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * What lays the song out anew without narrating it, a token new with each: a tune's first rendering (`SongNotations.arrival`), and
 * the chord rows that come and go with the drawing tools ([LocalKeepsChordRows]), as the pen has to find the song at rest. Null
 * until the first of them.
 */
@Composable
internal fun rememberArrival(notationArrival: Any?): Any? {
    val keepsChordRows = LocalKeepsChordRows.current
    val arrivals = remember { SongArrivals(keepsChordRows) }
    return remember(notationArrival, keepsChordRows) { arrivals.after(notationArrival, keepsChordRows) }
}

/** Whether an [arrival] ([rememberArrival]) new since the last composition lands in this one (see [SectionGlides]). */
@Composable
internal fun rememberIsArriving(arrival: Any?): Boolean {
    val seen = remember { SeenArrival() }
    val isArriving = arrival != null && arrival !== seen.value
    SideEffect { seen.value = arrival }
    return isArriving
}

/** The arrivals of a song opened with its chord rows kept or not ([keepsChordRows]), which is none itself. */
internal class SongArrivals(private var keepsChordRows: Boolean) {

    private var notationArrival: Any? = null
    private var last: Any? = null

    /** The token of the last arrival, a new one where either brings one. A [notationArrival] gone (a tune rendered again) is none. */
    fun after(notationArrival: Any?, keepsChordRows: Boolean): Any? {
        val isNew = keepsChordRows != this.keepsChordRows || notationArrival != null && notationArrival !== this.notationArrival
        if (isNew) last = Any()
        this.notationArrival = notationArrival
        this.keepsChordRows = keepsChordRows
        return last
    }
}

/** The arrival [SongLyrics] was last composed with. Not a state. */
private class SeenArrival(var value: Any? = null)
