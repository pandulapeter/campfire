/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_library
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_reset
import com.pandulapeter.campfire.presentation.resources.song_details_playing_override_setlist
import com.pandulapeter.campfire.presentation.ui.playing.PlayingOverrides
import kotlinx.coroutines.flow.StateFlow

/**
 * The card that names how the song is being played differently from its file where it is read, and takes all of it
 * back with one button. It reads the overrides live, so a reset folds it away while the sheet is open; the last values
 * it named stay in it while it does.
 */
@Composable
fun SongPlayingOverridesCard(
    playingOverrides: PlayingOverrides,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    song: Song,
    setlistFileName: String?,
) {
    val overrides = songPlayingOverrides(playingOverrides = playingOverrides, userPreferencesFlow = userPreferencesFlow, song = song, setlistFileName = setlistFileName)
    var shownOverrides by remember { mutableStateOf(overrides.labels) }
    if (overrides.labels.isNotEmpty()) shownOverrides = overrides.labels
    AnimatedVisibility(
        visible = overrides.labels.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (setlistFileName == null) {
                                Res.string.song_details_playing_override_library
                            } else {
                                Res.string.song_details_playing_override_setlist
                            },
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        // The color the steppers draw an overridden value in, which is what ties the two together.
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(text = shownOverrides.joinIsolated("  •  "))
                }
                TextButton(onClick = overrides.onReset) { Text(stringResource(Res.string.song_details_playing_override_reset)) }
            }
        }
    }
}
