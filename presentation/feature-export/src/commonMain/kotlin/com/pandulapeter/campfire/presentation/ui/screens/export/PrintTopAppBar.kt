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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_share
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.appBar.CampfireTopAppBar
import com.pandulapeter.campfire.presentation.ui.components.appBar.FittedAppBarTitle
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import org.jetbrains.compose.resources.painterResource

/** Close, the title and what is shared under it, and [shareLabel]'s button where the platform has a share sheet. */
@Composable
internal fun PrintTopAppBar(
    title: String,
    subtitle: String,
    shareLabel: String,
    canShare: Boolean,
    onShare: () -> Unit,
    onClose: () -> Unit,
) = CampfireTopAppBar(
    navigationIcon = {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_clear),
            label = stringResource(Res.string.close),
            onClick = onClose,
        )
    },
    title = {
        Column {
            FittedAppBarTitle(title)
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = nameStyle(subtitle, MaterialTheme.typography.bodyMedium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    },
    actions = {
        // One Cancel, on the save button, stands for both while the pages are drawn, whichever of the two started it.
        AnimatedVisibility(canShare, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_share),
                label = shareLabel,
                onClick = onShare,
            )
        }
    },
)
