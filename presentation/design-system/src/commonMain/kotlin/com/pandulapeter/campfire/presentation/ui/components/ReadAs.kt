/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/**
 * Has a screen reader say [text] for a part of a clickable row, in place of whatever the part draws. A text and never a
 * content description, which the row would merge with its other texts: the web then reads the description alone, leaving
 * the row's title unsaid, and iOS reads it beside the text it describes. Null leaves the part as it is.
 */
fun Modifier.readAs(text: String?) = if (text == null) this else clearAndSetSemantics { this.text = AnnotatedString(text) }
