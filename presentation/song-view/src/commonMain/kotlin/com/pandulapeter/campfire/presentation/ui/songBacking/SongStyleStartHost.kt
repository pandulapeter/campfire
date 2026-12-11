/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songBacking

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleStartSheet

/**
 * What a section's new style starts from ([SongBackingControls.startFrom], its styles sheet's New style): a blank
 * style or a copy of a starting point of its meter, which the style sheet then opens on, made the section's style there
 * ([SongStyleOpening.start]), so nothing is written before the sheet closes and its Undo takes it back.
 */
@Composable
fun SongStyleStartHost(controls: SongBackingControls?, styles: BackingStyles) {
    val pick = controls?.startFrom ?: return
    StyleStartSheet(
        styles = styles,
        timeSignature = pick.timeSignature,
        subtitle = "",
        onPicked = { choice, tab -> controls.openStyleSheet(SongStyleOpening(pick, styleName = null, start = StyleStart.StartingPoint(choice, tab))) },
        onBlank = { name -> controls.openStyleSheet(SongStyleOpening(pick, styleName = null, start = StyleStart.Blank(name))) },
        onDismiss = { controls.startFrom = null },
    )
}
