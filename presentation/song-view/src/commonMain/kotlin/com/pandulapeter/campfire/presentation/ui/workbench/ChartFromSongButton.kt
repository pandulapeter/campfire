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

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_from_song

/** The chart's heading's From a song…, on the Backing screen only, opening [ChartSongPickerSheet]. */
@Composable
internal fun ChartFromSongButton(onClick: () -> Unit) = TextButton(
    onClick = {
        println("Backing chart song picker opened")
        onClick()
    },
) { Text(stringResource(Res.string.backing_chart_from_song)) }
