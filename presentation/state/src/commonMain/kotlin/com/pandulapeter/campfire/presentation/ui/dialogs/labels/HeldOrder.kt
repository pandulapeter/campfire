/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

/**
 * This list ordered as [held] is, by [key], what [held] does not have after it in this list's own order. The label
 * sheets hold the library's order as they open: every tap is written at once and moves its label up the library's
 * usage order, and a row moving under the finger that ticked it is worse than an order a few taps stale.
 */
internal fun <T> List<T>.inHeldOrder(held: List<T>, key: (T) -> Any? = { it }): List<T> {
    val ranks = held.withIndex().associate { (index, item) -> key(item) to index }
    return sortedBy { ranks[key(it)] ?: Int.MAX_VALUE }
}
