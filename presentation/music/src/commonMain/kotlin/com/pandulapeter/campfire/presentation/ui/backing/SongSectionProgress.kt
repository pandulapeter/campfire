/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

/**
 * How far the section of the grids [environments], or the lyric section sung over a grid [sung], has played, from above
 * 0 to 1: the bars of its play heard so far, the one heard at the loop's bar [loopBar] included, over the play's bars
 * ([heard], `SongGridBacking.heard`). So it moves bar by bar as the lit bar does, and is whole on the play's last bar.
 * Null while the section is not the one heard (another section, the count-in, nothing playing: [loopBar] null).
 *
 * A grid section's bars are those of its grids at their own places (a section of lone rows counts them all as one). A sung
 * section's are those of the play heard ([SongHeardBar.occurrence]), so a recalled chorus sung over a grid starts again
 * from its first bar rather than going on from the chorus before it.
 */
fun songSectionProgressOf(
    heard: List<SongHeardBar>,
    loopBar: Int?,
    environments: List<Int>,
    sung: Int?,
): Float? {
    if (loopBar == null || heard.isEmpty()) return null
    val at = loopBar.mod(heard.size)
    val current = heard[at]
    fun isOfPlay(bar: SongHeardBar) = when (sung) {
        null -> bar.sung == null && bar.environment in environments
        else -> bar.sung == sung && bar.occurrence == current.occurrence
    }
    if (!isOfPlay(current)) return null
    val bars = heard.count(::isOfPlay)
    val played = (0..at).count { isOfPlay(heard[it]) }
    return played.toFloat() / bars
}
