/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.update

import androidx.compose.runtime.Composable

/** The web build sends no update check; its own daily request counts only on the website's origin (`app/web`). */
@Composable
internal actual fun isLaunchMarkedWithoutUpdateCheck() = false
