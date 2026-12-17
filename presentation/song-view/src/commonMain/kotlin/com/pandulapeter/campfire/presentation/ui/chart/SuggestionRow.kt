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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A quiet line in a chart offering one edit it can make, never made by itself: what it would do ([text]) and the one
 * press that does it or opens its sheet ([action], [onAction]), beside it while the text stands there on one line, else
 * under it: a sentence beside a button as long as itself would wrap to a word or two a line on a phone. At most
 * [SUGGESTION_MAX_WIDTH] wide, so on a wide window the button stays by the words it answers.
 */
@Composable
fun SuggestionRow(
    modifier: Modifier = Modifier,
    text: String,
    action: String,
    onAction: () -> Unit,
) = SuggestionContent(
    modifier = modifier.padding(top = 8.dp).widthIn(max = SUGGESTION_MAX_WIDTH).fillMaxWidth(),
    text = text,
    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
    action = action,
    onAction = onAction,
)

/** What a suggestion says and its press, on a sheet ([SuggestionRow]) or a card ([SuggestionCard]). */
@Composable
internal fun SuggestionContent(
    modifier: Modifier,
    text: String,
    textColor: Color,
    action: String,
    onAction: () -> Unit,
) = FlowRow(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = textColor,
    )
    TextButton(onClick = onAction) {
        Text(action)
    }
}

internal val SUGGESTION_MAX_WIDTH = 640.dp
