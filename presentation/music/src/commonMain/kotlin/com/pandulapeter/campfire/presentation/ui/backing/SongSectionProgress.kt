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
 * ([heard], `SongGridBacking.heard`), the bar heard counted as far as it has played ([barFraction], whole by default).
 * So with whole bars it moves bar by bar as the lit bar does, and is whole on the play's last bar; with the bar's own
 * fill it moves through the section as evenly as that fill moves through the bar.
 * Null while the section is not the one heard (another section, the count-in, nothing playing: [loopBar] null).
 *
 * A section of tabs' bars are those of its tabs ([tabs]), heard in the song or, one of them, alone, and a tune's its own
 * ([tune]). A grid section's bars are those of its grids at their own
 * places (a section of lone rows counts them all as one). A sung
 * section's are those of its play [occurrence] ([SongHeardBar.occurrence]), so the chorus written and each of its recalls
 * fill only while it is the one heard, the others waiting their turn; a null [occurrence] (a heading standing for every
 * play of the section, as the editor's Visual pane draws a section once) follows the play heard, starting again from its
 * first bar rather than going on from the play before it.
 */
fun songSectionProgressOf(
    heard: List<SongHeardBar>,
    loopBar: Int?,
    environments: List<Int>,
    sung: Int?,
    barFraction: Float = 1f,
    tabs: List<Int> = emptyList(),
    tune: Int? = null,
    occurrence: Int? = null,
): Float? {
    if (loopBar == null || heard.isEmpty()) return null
    val at = loopBar.mod(heard.size)
    val current = heard[at]
    fun isOfPlay(bar: SongHeardBar) = when {
        tabs.isNotEmpty() -> bar.isTab && bar.sung == null && bar.environment in tabs
        tune != null -> bar.isTune && bar.sung == null && bar.environment == tune
        sung == null -> bar.isGridAtPlace && bar.environment in environments
        else -> bar.sung == sung && bar.occurrence == (occurrence ?: current.occurrence)
    }
    if (!isOfPlay(current)) return null
    val bars = heard.count(::isOfPlay)
    val played = (0..at).count { isOfPlay(heard[it]) }
    return (played - 1 + barFraction.coerceIn(0f, 1f)) / bars
}
