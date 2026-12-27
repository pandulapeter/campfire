/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.importReport.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.followed_follow
import com.pandulapeter.campfire.presentation.resources.followed_follow_explanation
import com.pandulapeter.campfire.presentation.resources.ic_person
import org.jetbrains.compose.resources.painterResource

/**
 * The other thing to do with a shared link than to import it, with what tells the two apart: above the list rather than
 * beside Import, since the ticks and choices under it are about the import alone.
 */
@Composable
internal fun ImportReviewFollow(
    modifier: Modifier = Modifier,
    onFollow: () -> Unit,
) = Card(
    modifier = modifier,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.followed_follow_explanation),
            style = MaterialTheme.typography.bodyLarge,
        )
        FilledTonalButton(
            modifier = Modifier.align(Alignment.End),
            onClick = onFollow,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        ) {
            Icon(modifier = Modifier.size(ButtonDefaults.IconSize), painter = painterResource(Res.drawable.ic_person), contentDescription = null)
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(Res.string.followed_follow))
        }
    }
}
