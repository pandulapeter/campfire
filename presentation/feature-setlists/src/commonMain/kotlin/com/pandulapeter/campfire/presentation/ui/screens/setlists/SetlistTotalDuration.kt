/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import com.pandulapeter.campfire.data.model.setlist.SetlistItem
import com.pandulapeter.campfire.data.model.setlist.items
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistWithSongs
import kotlin.time.Duration

/**
 * How long a setlist takes to play, from the durations its songs show (`Song.shownDuration`: the backing's where one
 * writes none). [isMinimum] where some of them have none that could be read, or are missing from the library, since the
 * total then leaves them out rather than guessing at them.
 */
internal data class SetlistTotalDuration(val total: Duration, val isMinimum: Boolean)

/** The total of [durations], one per entry of the setlist, or null where not one of them is known. */
internal fun setlistTotalDuration(durations: List<Duration?>): SetlistTotalDuration? {
    val known = durations.filterNotNull()
    if (known.isEmpty()) return null
    return SetlistTotalDuration(total = known.fold(Duration.ZERO, Duration::plus), isMinimum = known.size < durations.size)
}

/**
 * How long the evening of the setlist takes, its breaks included; null where none of its songs says. A break without a length adds
 * nothing and leaves the total exact, as it may only part two sets.
 */
internal val SetlistWithSongs.totalDuration
    get() = setlistTotalDuration(entries.map { it.duration })?.let { songs ->
        songs.copy(total = setlist.items.filterIsInstance<SetlistItem.Break>().fold(songs.total) { total, item -> total + (item.setlistBreak.length ?: Duration.ZERO) })
    }

/**
 * How long each set takes to play, where breaks part the songs into more than one; empty where they do not, and where some set
 * has no song saying how long it is, since the sets are only worth reading side by side.
 */
internal val SetlistWithSongs.setDurations: List<SetlistTotalDuration>
    get() {
        val sets = mutableListOf<MutableList<Duration?>>()
        entries.forEachIndexed { index, entry ->
            if (sets.isEmpty() || setlist.entries[index].breaks.isNotEmpty()) sets += mutableListOf<Duration?>()
            sets.last() += entry.duration
        }
        val durations = sets.mapNotNull(::setlistTotalDuration)
        return if (sets.size > 1 && durations.size == sets.size) durations else emptyList()
    }

private val SetlistWithSongs.Entry.duration get() = (this as? SetlistWithSongs.Entry.Present)?.song?.shownDuration
