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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.christmas_painting
import com.pandulapeter.campfire.presentation.resources.whats_new_card_button
import com.pandulapeter.campfire.presentation.resources.whats_new_card_message
import com.pandulapeter.campfire.presentation.resources.whats_new_card_title
import com.pandulapeter.campfire.presentation.ui.components.HighlightedCard
import com.pandulapeter.campfire.presentation.ui.platform.WEBSITE_URL
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * What the card's button leads to, set with the card's texts for the release it is in: a page of Campfire's own website,
 * or a link to a zip the website offers, which is imported without leaving the app.
 */
private const val WHATS_NEW_CARD_URL = "${WEBSITE_URL}s/#2.site.setlist.christmas.Christmas%20by%20the%20Campfire"

/** The painting the card stands on, set with its texts too, or null for the plain card. */
private val WHATS_NEW_CARD_PAINTING: DrawableResource? = Res.drawable.christmas_painting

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
    HighlightedCard(
        modifier = modifier,
        title = title,
        message = stringResource(Res.string.whats_new_card_message),
        button = stringResource(Res.string.whats_new_card_button),
        onButtonPressed = {
            println("What's new: pressed the card's button")
            onOpen(WHATS_NEW_CARD_URL)
        },
        painting = WHATS_NEW_CARD_PAINTING?.let { painterResource(it) },
    )
}
