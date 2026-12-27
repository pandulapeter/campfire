/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.back
import com.pandulapeter.campfire.presentation.resources.ic_back
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.appBar.FittedAppBarTitle
import org.jetbrains.compose.resources.painterResource

/**
 * The name of the category a narrow window shows, and the way back to the list of them. A row rather than an app bar,
 * which would add the window's insets to the ones the screen is given, the navigation rail's room among them.
 */
@Composable
internal fun SettingsPageHeader(
    modifier: Modifier = Modifier,
    title: String,
    onBack: () -> Unit,
) = Row(
    modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 4.dp, end = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    CampfireIconButton(
        icon = painterResource(Res.drawable.ic_back),
        label = stringResource(Res.string.back),
        onClick = onBack,
    )
    CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.titleLarge) {
        Row(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) { FittedAppBarTitle(title) }
    }
}
