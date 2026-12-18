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
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace_chart
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip

/**
 * Replace the chart…, on the Backing screen only, opening [ChartPickerSheet]: a pill as the style's Replace… is, naming
 * what it replaces, since it stands beside the key and the tempo (and, over the text, beside the heading alone).
 */
@Composable
internal fun ChartReplaceButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val label = stringResource(Res.string.backing_chart_replace_chart)
    PickerChip(
        modifier = modifier,
        text = label,
        onClickLabel = label,
        onClick = {
            println("Backing chart picker opened")
            onClick()
        },
    )
}
