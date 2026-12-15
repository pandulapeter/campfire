/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

/**
 * The digits of [text] typed into a field of numbers, as the digits a song file keeps: a Persian or an Arabic keyboard
 * types its own (`۱۹۹۹`), which are the same numbers and would otherwise be dropped without a word.
 */
internal fun typedDigits(text: String): String = buildString {
    for (c in text) c.digitToIntOrNull()?.let(::append)
}
