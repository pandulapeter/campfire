/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.ui.components.DialogText
import com.pandulapeter.campfire.presentation.ui.components.DialogTitle
import com.pandulapeter.campfire.presentation.ui.components.ignoresPresses
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.isPastDoubleTap

@Composable
fun ConfirmationDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    isDestructive: Boolean = true,
    dismissLabel: String = stringResource(Res.string.cancel),
    extraButton: (@Composable () -> Unit)? = null,
    extraContent: (@Composable () -> Unit)? = null,
) {
    CloseWhenRequested(onDismiss)
    val isPastDoubleTap = isPastDoubleTap()
    AlertDialog(
        modifier = if (isPastDoubleTap) Modifier else Modifier.ignoresPresses(),
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = isPastDoubleTap),
        title = { DialogTitle(title) },
        text = { DialogText(text) { extraContent?.invoke() } },
        confirmButton = {
            TextButton(
                colors = if (isDestructive) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
                onClick = onConfirm,
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            // Wrapped, never squeezed: a long extra button on a narrow window would leave the dismiss button no width.
            FlowRow(horizontalArrangement = Arrangement.End) {
                extraButton?.invoke()
                TextButton(onClick = onDismiss) { Text(dismissLabel) }
            }
        },
    )
}
