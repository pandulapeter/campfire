/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_save

/**
 * A quiet line at the end of the Playing and Tempo sheets saying where what they change is kept (a setlist's entry or the
 * app's preferences), and that the song file stays as it is unless Save to song writes it: without it the steppers read
 * as editing the song. It scrolls with the steppers rather than being pinned, so it costs nothing of the sheet's pinned
 * height.
 *
 * Save to song follows it, at the end, only while there is something to write ([onSaveToSong] not null), sliding in and
 * out rather than staying disabled. Under the line rather than beside it: beside it, a long language at a large text size
 * squeezed the line into a column of syllables.
 */
@Composable
internal fun OverridesNote(
    modifier: Modifier = Modifier,
    text: String,
    onSaveToSong: (() -> Unit)?,
) = Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.End,
) {
    Text(
        modifier = Modifier.fillMaxWidth(),
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    // The last action stays while the button slides away, so it never leaves empty.
    val last = remember { LastAction() }
    onSaveToSong?.let { last.action = it }
    AnimatedVisibility(
        visible = onSaveToSong != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        TextButton(onClick = { last.action?.invoke() }) {
            Text(stringResource(Res.string.song_details_overrides_save))
        }
    }
}

private class LastAction(var action: (() -> Unit)? = null)
