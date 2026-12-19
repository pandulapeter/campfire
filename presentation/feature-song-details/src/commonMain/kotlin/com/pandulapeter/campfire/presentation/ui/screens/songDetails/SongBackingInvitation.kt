/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.components.playInvitation
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockRows
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * Where the halo inviting the reader to the song's backing button is drawn from: the button's middle and the songs' own
 * corner, both in the window ([SongBackingButton] and [songBackingInvitation] write them), so that the halo stands on the
 * button wherever the step buttons put it, and whether the button stands whole on the screen ([isButtonShown], as its
 * own visibility reports it), which the halo waits for.
 */
@Stable
internal class SongBackingInvitation {
    var isButtonShown by mutableStateOf(false)
    var buttonCenter by mutableStateOf<Offset?>(null)
    var origin by mutableStateOf(Offset.Zero)
}

/** A [SongBackingInvitation] kept for the screen's life. */
@Composable
internal fun rememberSongBackingInvitation() = remember { SongBackingInvitation() }

/**
 * The Metronome and Backing screens' halo ([playInvitation]) behind the songs, around the backing's button, until that
 * button is first pressed on this device (`UserPreferences.isSongBackingPlayed`; the press is the button's to remember,
 * so a section's chip or Space playing only drains it for now). Only on a song whose backing plays every section
 * ([DockRows.isBackingWhole]): a song with a gap is no song to start a backing on unprepared, so paging to one drains it.
 * Only once the button is on the screen, done arriving ([SongBackingInvitation.isButtonShown]): until then the halo
 * waits rather than pointing at an empty corner, and a screen opened before its button is no reason to end it.
 */
@Composable
internal fun Modifier.songBackingInvitation(
    invitation: SongBackingInvitation,
    dock: SongDockState,
    preferencesController: PreferencesController,
): Modifier {
    val preferences by preferencesController.userPreferences.collectAsStateWithLifecycle()
    val backing = dock.backing
    val isStopped = rememberSongBackingStop(backing) == null
    return onGloballyPositioned { invitation.origin = it.positionInRoot() }.playInvitation(
        isInvited = preferences?.isSongBackingPlayed == false,
        isStopped = isStopped,
        onPlayed = {},
        isPointing = dock.rows.isBackingWhole && invitation.isButtonShown,
        buttonCenter = { invitation.buttonCenter?.minus(invitation.origin) },
    )
}
