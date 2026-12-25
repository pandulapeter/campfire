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

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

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

/**
 * A message's bar, its action on a line of its own where it would leave the message too little room beside it. A message
 * taller than half its place, as a long one is at a large text size, scrolls, so that its end can be read and its action
 * is never pushed out of the window.
 */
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
    Snackbar(
        modifier = Modifier.padding(SNACKBAR_MARGIN),
        actionOnNewLine = isActionOnNewLine,
        action = action?.let { label ->
            {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = SnackbarDefaults.actionColor),
                    onClick = data::performAction,
                ) { Text(label) }
            }
        },
    ) {
        var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
        Text(
            modifier = if (constraints.hasBoundedHeight) {
                Modifier.withBaselinesInView { textLayout }.heightIn(max = maxHeight / 2).verticalScroll(rememberScrollState())
            } else {
                Modifier
            },
            text = message,
            onTextLayout = { textLayout = it },
        )
    }
}

/**
 * Gives a scrolling text the baselines of its room: the first line's at the top and the last line's at the bottom. Its own
 * are past the room and move as it scrolls, and [Snackbar] places the message and its action by them. A [text] that fits
 * keeps the ones it has.
 */
private fun Modifier.withBaselinesInView(text: () -> TextLayoutResult?) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val lines = text()?.let {
        mapOf<AlignmentLine, Int>(
            FirstBaseline to it.firstBaseline.roundToInt(),
            LastBaseline to (placeable.height - it.size.height + it.lastBaseline).roundToInt(),
        )
    }
    layout(placeable.width, placeable.height, lines.orEmpty()) { placeable.placeRelative(0, 0) }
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
