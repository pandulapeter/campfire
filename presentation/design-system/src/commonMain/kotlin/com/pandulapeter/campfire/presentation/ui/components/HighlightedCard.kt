/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import org.jetbrains.compose.resources.painterResource

/**
 * One thing set apart from what is around it, such as something to get from the website, in a color of its own.
 *
 * @param button Blank leaves the button out.
 * @param onClose Null leaves the close button out, for a card whose surroundings are closed instead.
 */
@Composable
fun HighlightedCard(
    modifier: Modifier = Modifier,
    title: String,
    message: String,
    button: String,
    isButtonEnabled: Boolean = true,
    onButtonPressed: () -> Unit,
    onClose: (() -> Unit)? = null,
) = Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Row {
        Column(
            modifier = Modifier.weight(1f).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                modifier = Modifier.semantics { heading() },
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (button.isNotBlank()) {
                OutlinedButton(
                    modifier = Modifier.padding(top = 4.dp),
                    onClick = onButtonPressed,
                    enabled = isButtonEnabled,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                    border = BorderStroke(width = 1.dp, color = LocalContentColor.current),
                ) {
                    Text(button)
                }
            }
        }
        if (onClose != null) {
            CampfireIconButton(
                modifier = Modifier.padding(top = 4.dp, end = 4.dp),
                icon = painterResource(Res.drawable.ic_clear),
                label = stringResource(Res.string.close),
                onClick = onClose,
            )
        }
    }
}
