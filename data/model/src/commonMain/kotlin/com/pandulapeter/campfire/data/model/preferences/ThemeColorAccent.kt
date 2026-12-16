/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/** Whether an accent can be picked beside this color, and this color as one: not the two that bring their own. */
val UserPreferences.ThemeColor.takesAccent get() = this != UserPreferences.ThemeColor.CAMPFIRE && this != UserPreferences.ThemeColor.SYSTEM
