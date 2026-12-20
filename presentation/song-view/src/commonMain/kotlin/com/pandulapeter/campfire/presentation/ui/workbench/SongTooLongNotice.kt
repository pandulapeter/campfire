/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.visual_song_too_long
import com.pandulapeter.campfire.presentation.resources.visual_song_too_long_hint
import com.pandulapeter.campfire.presentation.ui.components.EmptyState
import com.pandulapeter.campfire.presentation.ui.songView.model.LayoutBudget
import org.jetbrains.compose.resources.painterResource

/** What stands in the Visual pane's place for a song past the [LayoutBudget], naming the pane that shows and edits all of it. */
@Composable
internal fun SongTooLongNotice(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
) {
    LaunchedEffect(Unit) { println("Visual pane not drawn: the song is too long") }
    Box(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            icon = painterResource(Res.drawable.ic_attachment_document),
            title = stringResource(Res.string.visual_song_too_long),
            hint = stringResource(Res.string.visual_song_too_long_hint),
        )
    }
}
