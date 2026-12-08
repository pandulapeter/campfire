/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

/**
 * The Backing screen's two tabs, in their order: the groove, Campfire's own step notation of the style, and the chart,
 * the standard ChordPro grids it plays over. Two outputs of one draft, so two pages, under the transport both share.
 * The breadcrumbs name a tab by its [id].
 */
internal enum class BackingTab(val id: String) {
    GROOVE("groove"),
    CHART("chart"),
}
