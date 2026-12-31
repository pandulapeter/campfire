/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.launch

import com.pandulapeter.campfire.domain.api.preferences.StoreUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.songs.NoteSongOnScreenUseCase
import com.pandulapeter.campfire.domain.api.songs.TakeSongOnScreenUseCase
import org.koin.core.annotation.Factory

/**
 * What leaving the app stores for its next start: the preferences an earlier write could not (`PendingWrites`), and the song
 * on screen ([SongReopening]).
 */
@Factory
class LeavingUseCases(
    val storeUserPreferences: StoreUserPreferencesUseCase,
    internal val takeSongOnScreen: TakeSongOnScreenUseCase,
    internal val noteSongOnScreen: NoteSongOnScreenUseCase,
)
