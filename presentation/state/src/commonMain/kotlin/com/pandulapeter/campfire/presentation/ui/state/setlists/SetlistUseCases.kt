/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.domain.api.library.GetNewerVersionFilesUseCase
import com.pandulapeter.campfire.domain.api.setlists.CreateSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.EditSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.GetSetlistsUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateSetlistUseCase
import org.koin.core.annotation.Factory

/** The use cases of [SetlistsController], of the overrides a setlist's entries hold, and of `NewerVersionNotice`, which Koin hands the view model as one. */
@Factory
class SetlistUseCases(
    val get: GetSetlistsUseCase,
    val create: CreateSetlistUseCase,
    val edit: EditSetlistUseCase,
    val update: UpdateSetlistUseCase,
    val getNewerVersionFiles: GetNewerVersionFilesUseCase,
)
