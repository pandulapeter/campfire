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

import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard

/**
 * What a page hears of its song's backing ([GridBacking]). Every member reads state, and is read only where it is drawn
 * (a line's drawing, the page's follower), so a beat or a bar heard recomposes nothing else.
 */
interface BackingHearing {

    /** The bar heard where its grid is written, null while none is (a section sung over the grid included). */
    fun litBar(): SongHeardBar?

    /** The beat of this song heard, null while none is: how far into the lit bar the backing is ([GridBarProgress]). */
    fun heardBeat(): MetronomeBeat?

    /** The line and the chord heard in a lyric section sung over a grid, null while none is. */
    fun heardSung(): SungHeard?

    /** The tab's bar heard, in the song or looping alone, null while none is: lit with its moment ([TabMomentLight]). */
    fun heardTab(): TabHeard?

    /**
     * Whether what is heard is held still at the first moment of the bar the backing comes in at (song details' pause,
     * and its resume's count-in): its bar and its section lit and what was played dimmed as the beat says, but no bar
     * filled and no fret or note lit, since nothing moves through it until the backing plays again.
     */
    fun isHeld(): Boolean
}

/** A [BackingHearing] of the readers it is handed: [lit], [beat], [sung], and [tab]; never held. */
internal class BackingHearingOf(
    private val lit: () -> SongHeardBar? = { null },
    private val beat: () -> MetronomeBeat?,
    private val sung: () -> SungHeard? = { null },
    private val tab: () -> TabHeard? = { null },
) : BackingHearing {
    override fun litBar() = lit()
    override fun heardBeat() = beat()
    override fun heardSung() = sung()
    override fun heardTab() = tab()
    override fun isHeld() = false
}
