/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.whats_new_card_button
import com.pandulapeter.campfire.presentation.resources.whats_new_card_message
import com.pandulapeter.campfire.presentation.resources.whats_new_card_title
import com.pandulapeter.campfire.presentation.ui.platform.WEBSITE_URL

/**
 * What the card's button leads to, set with the card's texts for the release it is in: a page of Campfire's own website,
 * or a link to a zip the website offers, which is imported without leaving the app.
 */
private const val WHATS_NEW_CARD_URL = "${WEBSITE_URL}s/#2.site.setlist.christmas-2026.Christmas%20by%20the%20Campfire"

/**
 * The one thing a release sets apart from its list of changes, such as something to get from the website. A release
 * without one leaves the card's texts empty, and then nothing is drawn; a card without a button leaves only that empty.
 */
@Composable
internal fun WhatsNewCard(
    modifier: Modifier = Modifier,
    onOpen: (url: String) -> Unit,
) {
    val title = stringResource(Res.string.whats_new_card_title)
    if (title.isBlank()) return
    val button = stringResource(Res.string.whats_new_card_button)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(Res.string.whats_new_card_message),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (button.isNotBlank()) {
                OutlinedButton(
                    modifier = Modifier.padding(top = 4.dp),
                    onClick = {
                        println("What's new: pressed the card's button")
                        onOpen(WHATS_NEW_CARD_URL)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LocalContentColor.current),
                    border = BorderStroke(width = 1.dp, color = LocalContentColor.current),
                ) {
                    Text(button)
                }
            }
        }
    }
}
