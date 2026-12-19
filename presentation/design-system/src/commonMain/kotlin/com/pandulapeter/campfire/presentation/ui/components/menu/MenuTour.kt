/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.menu

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Every [OverflowMenu] composed while the screen tour runs (`ScreenTour` in `:presentation:shell`), in the order they
 * were composed, for the tour to open each of them: every menu and dropdown of the app is an [OverflowMenu] (its only
 * `DropdownMenu`), so a new one is toured without anybody naming it. Only the tour provides one; elsewhere [LocalMenuTour] is null and a menu
 * registers nothing.
 */
class MenuTour {
    private val composed = mutableListOf<OverflowMenuState>()

    /** How many menus have ever been composed, so that the tour can tell the ones composed after a moment. */
    var count = 0
        private set

    private val order = mutableMapOf<OverflowMenuState, Int>()

    /** The menus composed now that were composed after [count] read [since]. */
    fun menusSince(since: Int) = composed.filter { (order[it] ?: 0) >= since }

    /** Whether the menu of [state] is composed now, which one listed a moment ago ([menusSince]) need not be any more. */
    fun isComposed(state: OverflowMenuState) = state in order

    internal fun add(state: OverflowMenuState) {
        order[state] = count++
        composed += state
    }

    internal fun remove(state: OverflowMenuState) {
        composed -= state
        order -= state
    }
}

val LocalMenuTour = staticCompositionLocalOf<MenuTour?> { null }
