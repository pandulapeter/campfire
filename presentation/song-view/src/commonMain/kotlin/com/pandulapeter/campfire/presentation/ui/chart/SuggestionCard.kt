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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * A [SuggestionRow] on a hint card, in the colors of the editor's other offers (`ChordLinesAboveBanner`), where it heads
 * a page: on the page itself it would read as part of the song under it.
 */
@Composable
fun SuggestionCard(
    modifier: Modifier = Modifier,
    text: String,
    action: String,
    onAction: () -> Unit,
) = Surface(
    modifier = modifier.padding(vertical = 8.dp).widthIn(max = SUGGESTION_MAX_WIDTH).fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    SuggestionContent(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        text = text,
        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
        action = action,
        onAction = onAction,
    )
}
