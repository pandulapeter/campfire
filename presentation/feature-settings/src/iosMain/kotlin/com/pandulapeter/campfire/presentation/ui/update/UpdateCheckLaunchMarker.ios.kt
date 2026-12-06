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
import platform.Foundation.NSUserDefaults

/** A launch argument (`-CampfireNoUpdateCheck YES`) lands in the defaults' argument domain, for that launch alone. */
@Composable
internal actual fun isLaunchMarkedWithoutUpdateCheck() = NSUserDefaults.standardUserDefaults.boolForKey("CampfireNoUpdateCheck")
