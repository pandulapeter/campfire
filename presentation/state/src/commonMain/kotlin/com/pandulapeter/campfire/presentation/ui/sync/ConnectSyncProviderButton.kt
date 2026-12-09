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

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_cloud
import org.jetbrains.compose.resources.painterResource

/**
 * Connect, for one service, where it stands on a page of its own (the onboarding, the export's Link preview): the app's
 * cloud icon and the service's name in full, never a logo, so that each service's button looks like the other's.
 */
@Composable
fun ConnectSyncProviderButton(
    modifier: Modifier = Modifier,
    provider: SyncProviderId,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = Button(
    modifier = modifier,
    enabled = isEnabled,
    onClick = onClick,
) {
    Icon(
        modifier = Modifier.size(18.dp),
        painter = painterResource(Res.drawable.ic_cloud),
        contentDescription = null,
    )
    Text(
        modifier = Modifier.padding(start = 8.dp),
        text = stringResource(provider.connectLabel),
    )
}
