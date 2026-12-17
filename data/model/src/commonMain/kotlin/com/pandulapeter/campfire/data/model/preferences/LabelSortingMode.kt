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

/**
 * How the values of a filter group are ordered: [BY_USAGE] puts the ones the most songs carry first, which is what a
 * large library is filtered by, and [ALPHABETICAL] is for looking one up by its name.
 */
enum class LabelSortingMode(val id: String) {
    BY_USAGE("by_usage"),
    ALPHABETICAL("alphabetical"),
}
