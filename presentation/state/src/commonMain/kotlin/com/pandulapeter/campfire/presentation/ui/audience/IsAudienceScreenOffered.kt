/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/** Whether the audience screen is switched on, which it is until the preferences are read; without the songs there is nothing to show. */
val UserPreferences?.isAudienceScreenOffered get() = this == null || (isAudienceScreenEnabled && areSongsEnabled)
