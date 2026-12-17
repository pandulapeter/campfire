/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * [value], as the instance first composed with for as long as it stays equal to it. An edit reads the draft again, so what is read of it is
 * a new instance even where it did not change: kept, it leaves whatever is drawn from it, or remembered by it, as it is.
 */
@Composable
internal fun <T> rememberWhileEqual(value: T): T {
    // A plain holder rather than a state, as it is written while composing.
    val kept = remember { Kept(value) }
    if (kept.value != value) kept.value = value
    return kept.value
}

private class Kept<T>(var value: T)
