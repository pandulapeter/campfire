/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.deletion

import com.pandulapeter.campfire.domain.api.deletion.ForgetDeletedUseCase
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import com.pandulapeter.campfire.domain.api.songs.RestoreSongUseCase
import org.koin.core.annotation.Factory

/** The use cases of [RecentlyDeletedController], which Koin hands it as one. */
@Factory
class RecentlyDeletedUseCases(
    internal val getRecentlyDeleted: GetRecentlyDeletedUseCase,
    internal val restoreSong: RestoreSongUseCase,
    internal val restoreSetlist: RestoreSetlistUseCase,
    internal val forget: ForgetDeletedUseCase,
)
