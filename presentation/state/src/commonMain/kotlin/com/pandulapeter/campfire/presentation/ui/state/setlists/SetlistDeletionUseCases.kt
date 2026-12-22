/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.setlists

import com.pandulapeter.campfire.domain.api.setlists.DeleteSetlistUseCase
import com.pandulapeter.campfire.domain.api.setlists.RestoreSetlistUseCase
import org.koin.core.annotation.Factory

/** The use cases of [SetlistDeletionController], which Koin hands it as one. */
@Factory
class SetlistDeletionUseCases(
    internal val delete: DeleteSetlistUseCase,
    internal val restore: RestoreSetlistUseCase,
)
