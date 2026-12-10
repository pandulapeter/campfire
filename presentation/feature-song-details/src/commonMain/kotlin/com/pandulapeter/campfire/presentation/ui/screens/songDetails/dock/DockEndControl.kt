/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/** What stands in the dock's bottom end corner ([DockRows.hasEndControl]): the tempo chip, or in its place the backing's play and stop. */
@Immutable
internal sealed interface DockEndControl {

    /** The click's tempo chip ([DockTempoChip]). */
    @Immutable
    data class Tempo(val tempo: DockTempo) : DockEndControl

    /** The backing's play and stop of the song [fileName] ([DockBackingChip]), with the metronome off. */
    @Immutable
    data class Backing(val controls: SongBackingControls, val fileName: String) : DockEndControl
}

/**
 * The [DockEndControl] of [rows]: the tempo chip of the page's [tempo] where they have one, else the backing's play and
 * stop of the song [fileName] where they have that and the screen plays backings ([backing]); null for neither, and
 * while the page has not said its tempo.
 */
internal fun dockEndControlOf(rows: DockRows, tempo: DockTempo?, backing: SongBackingControls?, fileName: String?): DockEndControl? = when {
    rows.hasTempo -> tempo?.let(DockEndControl::Tempo)
    rows.hasBackingButton && backing != null && fileName != null -> DockEndControl.Backing(backing, fileName)
    else -> null
}

/** [control] drawn [height] tall, tall beside diagrams ([isTall]) and smaller there on a narrow window ([isCompact]). */
@Composable
internal fun DockEndControlChip(
    modifier: Modifier = Modifier,
    control: DockEndControl,
    metronome: DockMetronome,
    height: Dp,
    isTall: Boolean = false,
    isCompact: Boolean = false,
) = when (control) {
    is DockEndControl.Tempo -> DockTempoChip(modifier = modifier, tempo = control.tempo, metronome = metronome, height = height, isTall = isTall, isCompact = isCompact)
    is DockEndControl.Backing -> DockBackingChip(
        modifier = modifier,
        backing = control.controls,
        fileName = control.fileName,
        height = height,
        isTall = isTall,
        isCompact = isCompact,
    )
}
