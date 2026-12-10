/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.songInfo.SongInfoCard
import kotlinx.coroutines.flow.StateFlow

/**
 * The card of what the song is at the head of the Visual pane, the one the preview starts the song with ([SongInfoCard]):
 * one line opening the About the song sheet ([onOpen]), whose Song defaults are where the pane's song is given its key,
 * capo, tempo, and time signature, so that the two panes show and edit the song's details the same way. Read off the
 * draft the pane edits ([reading]), as wide as the chart's sections. Folded in a wide window's side panel too: one
 * behaviour everywhere, and the panel's room goes to the groove.
 */
@Composable
internal fun EditorSongInfo(
    reading: BackingDraftReading,
    onOpen: () -> Unit,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
) {
    val preferences by userPreferences.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current
    SongInfoCard(
        modifier = Modifier.padding(
            start = contentPadding.calculateStartPadding(layoutDirection) + CARD_MARGIN,
            end = contentPadding.calculateEndPadding(layoutDirection) + CARD_MARGIN,
            top = CARD_MARGIN,
        ),
        metadata = reading.song.metadata,
        onOpen = onOpen,
        fontScale = preferences?.fontScale ?: UserPreferences.DEFAULT_FONT_SCALE,
    )
}

/** The room around the card: the preview's, which the chart's sections keep from the pane's edges too. */
private val CARD_MARGIN = 16.dp
