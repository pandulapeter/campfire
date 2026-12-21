/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What a [SuggestionCard] says and its presses: what the edit would do ([text]) and the one press that does it or opens
 * its sheet ([action], [onAction]), beside it while the text stands there on one line, else under it: a sentence beside a
 * button as long as itself would wrap to a word or two a line on a phone. Then the press that puts the offer away, where
 * it can be ([dismiss], [onDismiss]): a worded button, since an icon in a corner says nothing of what closing it means.
 * The sentence and the buttons' labels stand on one keyline, [textInset] from either edge: the buttons reach
 * [BUTTON_LABEL_INSET] past what they draw, so their row starts that much nearer the edge. The sentence is padded to a
 * button's height, so it is centered beside one and stands as far from the card's top as a label does from its bottom.
 */
@Composable
internal fun SuggestionContent(
    modifier: Modifier,
    text: String,
    textColor: Color,
    action: String,
    onAction: () -> Unit,
    dismiss: String?,
    onDismiss: () -> Unit,
    textInset: Dp,
) = FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.padding(horizontal = textInset, vertical = 10.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
    )
    FlowRow(modifier = Modifier.padding(horizontal = textInset - BUTTON_LABEL_INSET)) {
        TextButton(onClick = onAction) {
            Text(action)
        }
        if (dismiss != null) {
            TextButton(onClick = onDismiss) {
                Text(dismiss)
            }
        }
    }
}

internal val SUGGESTION_MAX_WIDTH = 640.dp

/** How far from a suggestion's edge its words stand where nothing asks for another keyline. */
internal val SUGGESTION_TEXT_INSET = 16.dp

/** How far inside its own bounds a text button's label is drawn. */
private val BUTTON_LABEL_INSET = 12.dp
