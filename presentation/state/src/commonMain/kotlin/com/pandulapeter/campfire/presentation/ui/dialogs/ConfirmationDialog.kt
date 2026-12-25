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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.cancel
import com.pandulapeter.campfire.presentation.ui.components.DialogTitle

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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { DialogTitle(title) },
        // Scrolling, since the dialog clips its text slot: a long sentence at the largest text size on a small phone, the
        // Disconnect confirmation's four in German above all, would otherwise hide its end and the extra content under it.
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text)
                extraContent?.invoke()
            }
        },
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
