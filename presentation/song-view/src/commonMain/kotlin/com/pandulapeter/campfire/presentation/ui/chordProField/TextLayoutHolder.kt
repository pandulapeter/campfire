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

import androidx.compose.ui.text.TextLayoutResult

/** The field's text layout as it last reported it, kept outside the snapshot system: it is read only by the reveals and the problems drawn, never while composing. */
internal class TextLayoutHolder {
    var getResult: () -> TextLayoutResult? = { null }
}
