/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoopGroove
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The groove of [session]'s loop heard at the beat heard last, null while none plays: what a groove's chip marks as playing. */
@Composable
internal fun rememberHeardGroove(session: BackingSession): State<BackingLoopGroove?> {
    val loop by session.player.loop.collectAsStateWithLifecycle()
    return remember(session, loop) {
        session.player.heardBeat.map { beat -> beat?.accompanimentBar?.let { loop?.grooveAt(it) } }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(null)
}

/**
 * The [beat] heard with the whole song's bar in place of [loop]'s ([BackingLoop.songBarOf]), so that a page of the whole
 * song lights the part a loop limited to one groove plays. The loop is read rather than keyed, being new on every edit.
 */
@Composable
internal fun rememberSongBeat(beat: State<MetronomeBeat?>, loop: BackingLoop?): State<MetronomeBeat?> {
    val currentLoop by rememberUpdatedState(loop)
    return remember(beat) {
        derivedStateOf { beat.value?.let { heard -> heard.copy(accompanimentBar = heard.accompanimentBar?.let { currentLoop?.songBarOf(it) ?: it }) } }
    }
}
