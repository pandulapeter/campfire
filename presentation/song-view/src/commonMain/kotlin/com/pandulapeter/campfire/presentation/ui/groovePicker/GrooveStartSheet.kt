/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.groovePicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab

/**
 * The starting points of a song's groove ([GroovePickerSheet] in a song's context, titled Starting point): From scratch
 * first on every tab ([onBlank], a blank groove named as the workbench names a new one), then the built-ins, the library's
 * grooves, and the songs' styles of [timeSignature], none of them marked, since whatever is picked becomes a copy that is
 * the song's own groove and no longer the starting point. The song is named under the title ([subtitle]).
 */
@Composable
fun GrooveStartSheet(
    grooves: BackingGrooves,
    timeSignature: TimeSignature,
    subtitle: String,
    onPicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onBlank: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val choices by grooves.choices.collectAsStateWithLifecycle()
    val blankName = stringResource(Res.string.backing_new_groove)
    GroovePickerSheet(
        choices = choices,
        style = null,
        origin = null,
        timeSignature = timeSignature,
        normalizeForSearch = grooves.normalizeForSearch,
        onPicked = onPicked,
        onNewGroove = null,
        libraryGrooves = grooves,
        title = stringResource(Res.string.groove_starting_point),
        subtitle = subtitle,
        onFromScratch = { onBlank(blankName) },
        onDismiss = onDismiss,
    )
}
