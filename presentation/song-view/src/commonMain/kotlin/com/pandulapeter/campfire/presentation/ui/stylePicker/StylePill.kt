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
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import org.jetbrains.compose.resources.painterResource

/**
 * A pill that changes a style: the shared [PickerChip] led by the style mark the Visual pane's style chips carry, so that
 * every control picking, starting, or pouring a style reads as one, wherever it stands. [lengthOf] as [PickerChip] takes it.
 */
@Composable
fun StylePill(
    modifier: Modifier = Modifier,
    text: String,
    onClickLabel: String,
    isEnabled: Boolean = true,
    lengthOf: String = text,
    onClick: () -> Unit,
) = PickerChip(
    modifier = modifier,
    text = text,
    onClickLabel = onClickLabel,
    isEnabled = isEnabled,
    icon = painterResource(Res.drawable.ic_backing),
    lengthOf = lengthOf,
    onClick = onClick,
)
