/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.presentation.ui.songView.SongModelBuild
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModelCache

/** How the song pages build their models: kept in [cache] where there is one, applied once the pages are quiet. */
@Composable
internal fun rememberSongModelBuild(cache: SongLyricsModelCache?, pagerState: PagerState): SongModelBuild {
    val isQuiet = rememberIsSongScreenQuiet(pagerState)
    return remember(cache, isQuiet) { SongModelBuild(cache, isQuiet) }
}
