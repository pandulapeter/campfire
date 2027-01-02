/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.presentation.ui.state.NewerVersionNotice
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistUseCases

/** The view model's [NewerVersionNotice]. */
internal fun CampfireViewModel.newerVersionNotice(useCases: SetlistUseCases) =
    NewerVersionNotice(scope = viewModelScope, newerVersionFiles = useCases.getNewerVersionFiles(), messageSink = messageSink)
