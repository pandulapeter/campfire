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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import kotlinx.coroutines.flow.collectLatest

/**
 * What the song's backing has played of the section [section] (its index among those laid out), read from the
 * [backing]'s state ([SongPlayOrder]): nothing while it plays nothing, so stopping it brings every line back.
 */
@Stable
internal class SectionPlays(private val order: SongPlayOrder, private val backing: GridBacking, private val section: Int) {

    /**
     * Whether every line of the section the backing plays has been played, or the backing has skipped a section it
     * plays nothing of: the chunk is dimmed then, not each line.
     */
    fun isSectionPlayed(): Boolean {
        val at = heardIndex() ?: return false
        return order.isSectionPlayed(section, at, backing.heardSung())
    }

    /** Whether the grid line [key] is dimmed by itself: played, in a section with lines still ahead. */
    fun isGridLineDimmed(key: GridLineKey): Boolean {
        val at = heardIndex() ?: return false
        return order.isGridLinePlayed(section, key, at) && !order.isSectionPlayed(section, at, backing.heardSung())
    }

    /** Whether the sung [line] is dimmed by itself: sung, in a section with lines still ahead. */
    fun isSungLineDimmed(line: SungLine): Boolean {
        val at = heardIndex() ?: return false
        val sung = backing.heardSung()
        return order.isSungLinePlayed(section, line, at, sung) && !order.isSectionPlayed(section, at, sung)
    }

    private fun heardIndex() = order.indexOf(backing.heardBeat()?.accompanimentBar)
}

/** What the backing has played of the section a chunk draws, provided around each chunk on song details alone. */
internal val LocalSectionPlays = staticCompositionLocalOf<SectionPlays?> { null }

/**
 * Dims what this draws once [isDimmed], and brings it back once not, both faded: read only by its layer and a coroutine,
 * so a bar heard recomposes nothing. Only the alpha changes, never the layout.
 */
@Composable
internal fun Modifier.dimmedOncePlayed(isDimmed: () -> Boolean): Modifier {
    val currentIsDimmed by rememberUpdatedState(isDimmed)
    // Read without observation, or the composition would read the backing's state and compose again with every beat.
    val alpha = remember { Animatable(if (Snapshot.withoutReadObservation { isDimmed() }) PLAYED_ALPHA else 1f) }
    LaunchedEffect(alpha) {
        snapshotFlow { currentIsDimmed() }.collectLatest { alpha.animateTo(if (it) PLAYED_ALPHA else 1f, tween(DIMMING_MILLIS)) }
    }
    return graphicsLayer { this.alpha = alpha.value }
}

private const val PLAYED_ALPHA = 0.45f
private const val DIMMING_MILLIS = 400
