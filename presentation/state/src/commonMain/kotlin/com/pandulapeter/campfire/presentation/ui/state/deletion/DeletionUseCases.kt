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

import com.pandulapeter.campfire.domain.api.setlists.UpdateDeletedSetlistsUseCase
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistDeletionUseCases
import com.pandulapeter.campfire.presentation.ui.state.songs.SongDeletionUseCases
import org.koin.core.annotation.Factory

/** What deletes a song or a setlist, brings it back, lists what can be brought back, and changes what waits to be, which Koin hands the view model as one. */
@Factory
class DeletionUseCases(
    val songs: SongDeletionUseCases,
    val setlists: SetlistDeletionUseCases,
    val recentlyDeleted: RecentlyDeletedUseCases,
    val updateDeletedSetlists: UpdateDeletedSetlistsUseCase,
)
