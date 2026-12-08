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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText

/**
 * What the chart part writes: [draft] as a song file holds its chart, its header (`{key}`, `{tempo}`, `{time}`) and its
 * labelled grids, every style of its own and the line naming the one it plays taken out, since those are the Groove
 * tab's. Blank lines a removed block leaves at either end are trimmed, every other line kept as written.
 */
internal fun chartPreviewOf(draft: String): String {
    val withoutStyles = ChordProBacking.stylesIn(draft).fold(draft) { text, style -> ChordProBacking.withoutStyle(text, style.name) }
    return ChordProBacking.withStyleName(withoutStyles, null).trim('\n', '\r')
}

/** What the groove part writes: the style [draft] plays, as the lines of a style block alone, or nothing where it has none. */
internal fun groovePreviewOf(draft: String): String = BackingDraftText.styleOf(draft)?.let { ChordProBacking.linesOf(it).joinToString("\n") }.orEmpty()
