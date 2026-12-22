/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongDetailsSteps
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.SongDockState
import com.pandulapeter.campfire.presentation.ui.theme.darkAccentColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext

/**
 * Keeps the audience screen on the page the performer reads, for as long as there is one ([AudienceController.target]):
 * with none, nothing here is composed, watched, or built. Only the reading of the page ([AudiencePageReader]) runs where
 * the performer's page is drawn; the audience's is made of it in the background, the last one asked for winning.
 *
 * @param isImportPreview Whether [songs] are an import's, which are for the performer alone to look through: the audience's
 *   screen is black until one is in the library.
 */
@Composable
internal fun AudiencePublisher(
    controller: AudienceController,
    songs: List<Song>,
    pagerState: PagerState,
    dock: SongDockState,
    steps: SongDetailsSteps,
    songRenderer: SongRenderer,
    userPreferences: UserPreferences?,
    isImportPreview: Boolean,
) {
    val target by controller.target.collectAsStateWithLifecycle()
    if (target == null || isImportPreview) return
    // The dock's state and the steps are new instances on every change of theirs, which must not start the page over.
    val reader = remember(pagerState) { AudiencePageReader(pagerState = pagerState) }
    val latestDock by rememberUpdatedState(dock)
    val latestSteps by rememberUpdatedState(steps)
    val latestSongs by rememberUpdatedState(songs)
    val accentColor by rememberUpdatedState(darkAccentColor(userPreferences).toArgb() and RGB_MASK)
    val builder = remember(songRenderer) { AudienceFrameSource(songRenderer) }
    LaunchedEffect(controller, reader, builder) {
        val sources = snapshotFlow { reader.read(dock = latestDock, steps = latestSteps, songs = latestSongs)?.let { it to accentColor } }.filterNotNull().distinctUntilChanged()
        combine(sources, controller.mode) { (source, color), mode -> Triple(source, color, mode) }.collectLatest { (source, color, mode) ->
            controller.publish(owner = reader, frame = withContext(Dispatchers.Default) { builder.frameOf(source, mode, color) })
        }
    }
    DisposableEffect(controller, reader) {
        onDispose { controller.clear(owner = reader) }
    }
}

/** An accent colour without its opacity, which is always whole. */
private const val RGB_MASK = 0xFFFFFF
