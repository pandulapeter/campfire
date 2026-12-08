/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.runtime.Immutable

/**
 * Every occurrence of what is searched for, for the field to draw behind the text, and the one the search is at, for it
 * to draw differently and scroll into view.
 */
@Immutable
class SearchHighlights(
    val matchStarts: List<Int>,
    val length: Int,
    val currentIndex: Int,
)
