/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.sp

/**
 * Draws the messages [Messages] shows when [place] is where they are drawn now ([MessagePlaces.isPresentedIn]). Only one
 * place composes its host at a time: two hosts of the one state would both draw the same message.
 */
@Composable
fun MessagesPresenter(
    modifier: Modifier = Modifier,
    place: Any,
) {
    val places = LocalMessagePlaces.current ?: return
    if (places.isPresentedIn(place)) {
        SnackbarHost(
            modifier = modifier,
            hostState = places.hostState,
        ) { data ->
            MessageSnackbar(data = data)
        }
    }
}

/** A message's bar, its action on a line of its own where it would leave the message too little room beside it. */
@Composable
private fun MessageSnackbar(data: SnackbarData) = BoxWithConstraints {
    val message = data.visuals.message
    val action = data.visuals.actionLabel
    val textMeasurer = rememberTextMeasurer()
    val messageStyle = MaterialTheme.typography.bodyMedium
    val actionStyle = MaterialTheme.typography.labelLarge
    val density = LocalDensity.current
    val isActionOnNewLine = remember(message, action, density, messageStyle, actionStyle, constraints.maxWidth) {
        action != null && with(density) {
            isMessageSqueezed(
                width = minOf(maxWidth - SNACKBAR_MARGIN * 2, SNACKBAR_MAX_WIDTH).toPx(),
                longestWordWidth = textMeasurer.measure(text = message, style = messageStyle).multiParagraph.intrinsics.minIntrinsicWidth,
                minMessageWidth = MIN_MESSAGE_WIDTH.toPx(),
                actionWidth = textMeasurer.measure(text = action, style = actionStyle, maxLines = 1).size.width + SNACKBAR_PADDING.toPx(),
            )
        }
    }
    Snackbar(snackbarData = data, actionOnNewLine = isActionOnNewLine)
}

/**
 * Whether an action [actionWidth] wide leaves its message, in a bar [width] wide, under a third of it, less than its longest
 * word, or less than [minMessageWidth], where a sentence would run on one or two words a line.
 */
internal fun isMessageSqueezed(width: Float, longestWordWidth: Float, minMessageWidth: Float, actionWidth: Float) =
    width - actionWidth < maxOf(longestWordWidth, minMessageWidth, width / 3)

/** About twenty letters of a message, in its own unit, so that a large text size asks for as many. */
private val MIN_MESSAGE_WIDTH = 140.sp

/** What Material lays a bar out with: the room around it, the widest it gets, and the room beside and between its two texts. */
private val SNACKBAR_MARGIN = 12.dp
private val SNACKBAR_MAX_WIDTH = 600.dp
private val SNACKBAR_PADDING = 56.dp
