/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource

/**
 * What a [SuggestionCard] says and its presses: what the edit would do ([text]) and the one press that does it or opens
 * its sheet ([action], [onAction]), beside it while the text stands there on one line, else under it: a sentence beside a
 * button as long as itself would wrap to a word or two a line on a phone. Then the button that closes the offer, where it
 * can be closed ([onClose]).
 */
@Composable
internal fun SuggestionContent(
    modifier: Modifier,
    text: String,
    textColor: Color,
    action: String,
    onAction: () -> Unit,
    onClose: (() -> Unit)?,
) = FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onAction) {
            Text(action)
        }
        if (onClose != null) {
            CampfireIconButton(icon = painterResource(Res.drawable.ic_clear), label = stringResource(Res.string.close), onClick = onClose)
        }
    }
}

internal val SUGGESTION_MAX_WIDTH = 640.dp
