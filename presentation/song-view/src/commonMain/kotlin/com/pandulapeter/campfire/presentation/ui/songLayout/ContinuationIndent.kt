/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.em

/**
 * How far the rows a line of lyrics goes on in are set in, in ems, so that a line broken by its column is not taken for two
 * of the song's: on the page and on the audience screen alike.
 */
const val CONTINUATION_INDENT = 0.9f

/** [CONTINUATION_INDENT] for a line of lyrics the text engine wraps, on the side its paragraph is read from. */
internal val ContinuationTextIndent = TextIndent(restLine = CONTINUATION_INDENT.em)
