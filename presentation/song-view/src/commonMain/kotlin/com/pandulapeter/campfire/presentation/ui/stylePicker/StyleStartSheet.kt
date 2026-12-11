/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.stylePicker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_starting_point
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.StyleChoice
import com.pandulapeter.campfire.presentation.ui.backing.StylePickerTab

/**
 * The starting points of a song's style ([StylePickerSheet] in a song's context, titled Starting point): From scratch
 * first on every tab ([onBlank], a blank style named as the workbench names a new one), then the built-ins, the library's
 * styles, and the songs' styles of [timeSignature], none of them marked, since whatever is picked becomes a copy that is
 * the song's own style and no longer the starting point. The song is named under the title ([subtitle]).
 */
@Composable
fun StyleStartSheet(
    styles: BackingStyles,
    timeSignature: TimeSignature,
    subtitle: String,
    onPicked: (StyleChoice, StylePickerTab) -> Unit,
    onBlank: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val choices by styles.choices.collectAsStateWithLifecycle()
    val blankName = stringResource(Res.string.backing_new_style)
    StylePickerSheet(
        choices = choices,
        style = null,
        origin = null,
        timeSignature = timeSignature,
        normalizeForSearch = styles.normalizeForSearch,
        onPicked = onPicked,
        onNewStyle = null,
        libraryStyles = styles,
        title = stringResource(Res.string.style_starting_point),
        subtitle = subtitle,
        onFromScratch = { onBlank(blankName) },
        onDismiss = onDismiss,
    )
}
