/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProSearch

import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

/**
 * Placed on the field [search] searches, so that a Find picked from a menu still opens on what was selected in the field:
 * the menu's popup takes the focus first, and the field collapses its selection as it loses it.
 */
fun Modifier.keepsSelectionForSearch(search: EditorSearch) = onFocusChanged { search.noteFieldFocus(it.hasFocus) }
