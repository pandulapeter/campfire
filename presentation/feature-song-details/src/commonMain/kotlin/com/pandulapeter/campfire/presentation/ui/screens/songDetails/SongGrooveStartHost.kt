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
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveStartSheet

/**
 * What a section's new groove starts from ([SongBackingControls.startFrom], its grooves sheet's New groove): a blank
 * groove or a copy of a starting point of its meter, which the groove sheet then opens on, made the section's groove there
 * ([SongGrooveOpening.start]), so nothing is written before the sheet closes and its Undo takes it back.
 */
@Composable
internal fun SongGrooveStartHost(controls: SongBackingControls?, grooves: BackingGrooves, subtitle: String) {
    val pick = controls?.startFrom ?: return
    GrooveStartSheet(
        grooves = grooves,
        timeSignature = pick.timeSignature,
        subtitle = subtitle,
        onPicked = { choice, tab -> controls.openGrooveSheet(SongGrooveOpening(pick, groove = null, start = GrooveStart.StartingPoint(choice, tab))) },
        onBlank = { name -> controls.openGrooveSheet(SongGrooveOpening(pick, groove = null, start = GrooveStart.Blank(name))) },
        onDismiss = { controls.startFrom = null },
    )
}
