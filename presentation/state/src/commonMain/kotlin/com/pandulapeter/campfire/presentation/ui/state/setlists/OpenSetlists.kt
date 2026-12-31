/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Has a song open from a setlist follow it as a sync run renames it, where the entries are the same songs played alike. One
 * that is gone otherwise is no longer heard: what it said of a song may be of another text than the file has by now.
 *
 * @param known Every setlist the library has now.
 */
class OpenSetlists(
    private val known: StateFlow<List<Setlist>>,
    private val backStack: List<CampfireDestination>,
) {
    /** Every setlist's entries by its name, an open one's as last seen, so that a rename whose two halves arrive apart is still told. */
    private var seen = emptyMap<String, List<Setlist.Entry>>()

    /** Watches the library, [onRenamed] being told the old and the new name of an open setlist. */
    fun start(scope: CoroutineScope, onRenamed: (from: String, to: String) -> Unit) = scope.launch {
        combine(known, snapshotFlow { backStack.openSetlistFileNames() }, ::Pair).collect { (setlists, open) ->
            val current = setlists.associate { it.fileName to it.entries }
            // Until the last one open is closed, what appears stays new to it, and what went stays told apart from it.
            seen = if (open.isEmpty() || seen.isEmpty()) current else seen.mapValues { (fileName, entries) -> current[fileName] ?: entries } + current.filterKeys { it in open }
            setlistRenames(previous = seen, current = current).filterKeys { it in open }.forEach { (from, to) ->
                println("Setlist renamed elsewhere, its open song follows")
                seen = seen - from + (to to current.getValue(to))
                onRenamed(from, to)
            }
        }
    }

    private fun List<CampfireDestination>.openSetlistFileNames() = mapNotNullTo(mutableSetOf()) { (it as? CampfireDestination.SongDetails)?.setlistFileName }
}
