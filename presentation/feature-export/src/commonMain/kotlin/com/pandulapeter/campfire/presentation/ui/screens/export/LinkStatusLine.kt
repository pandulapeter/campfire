/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.share_status_attention
import com.pandulapeter.campfire.presentation.resources.share_status_open_settings
import com.pandulapeter.campfire.presentation.resources.share_status_orphaned
import com.pandulapeter.campfire.presentation.resources.share_status_up_to_date
import com.pandulapeter.campfire.presentation.resources.share_status_updating
import com.pandulapeter.campfire.presentation.resources.share_status_waiting
import com.pandulapeter.campfire.presentation.resources.share_too_large_to_update

/** Whether the link carries the latest changes ([status]), with the way to Settings where only that can help. */
@Composable
internal fun LinkStatusLine(
    status: LinkStatus,
    onOpenSettings: () -> Unit,
) = AnimatedContent(
    targetState = status,
    transitionSpec = { fadeIn() togetherWith fadeOut() },
    contentAlignment = Alignment.TopCenter,
) { shown ->
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(shown.text),
            modifier = Modifier.widthIn(max = MAX_LINK_TEXT_WIDTH),
            style = MaterialTheme.typography.bodyMedium,
            color = if (shown == LinkStatus.TOO_LARGE || shown == LinkStatus.NEEDS_ATTENTION) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (shown == LinkStatus.NEEDS_ATTENTION) {
            TextButton(onClick = onOpenSettings) { Text(stringResource(Res.string.share_status_open_settings)) }
        }
    }
}

private val LinkStatus.text
    get() = when (this) {
        LinkStatus.ORPHANED -> Res.string.share_status_orphaned
        LinkStatus.TOO_LARGE -> Res.string.share_too_large_to_update
        LinkStatus.UPDATING -> Res.string.share_status_updating
        LinkStatus.WAITING_FOR_CONNECTION -> Res.string.share_status_waiting
        LinkStatus.NEEDS_ATTENTION -> Res.string.share_status_attention
        LinkStatus.UP_TO_DATE -> Res.string.share_status_up_to_date
    }
