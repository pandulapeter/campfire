/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.localization.stringResource

/**
 * [ConnectSyncProviderButton] with, where [isFolderDescribed] says so for the services the build [offered], the line
 * saying where the service's folder is right under it, as Settings' Connect rows have it in their description.
 */
@Composable
fun ConnectSyncProviderOption(
    modifier: Modifier = Modifier,
    provider: SyncProviderId,
    offered: List<SyncProviderId>,
    horizontalAlignment: Alignment.Horizontal,
    onClick: () -> Unit,
) = Column(
    modifier = modifier,
    horizontalAlignment = horizontalAlignment,
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    ConnectSyncProviderButton(provider = provider, onClick = onClick)
    if (provider.isFolderDescribed(offered)) {
        Text(
            text = stringResource(provider.folderDescription),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = if (horizontalAlignment == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start,
        )
    }
}
