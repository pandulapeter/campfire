/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Stable
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent

/**
 * What the Visual pane adds among the song's parts: what Add and Add bars put after a block ([onAdded], [PartAddition]);
 * a change between a block and the one before it, its sheet opened ([onChangeAddedBefore]); a lyric section after a block
 * ([onSectionAdded], null for before the first, answering where the section added stands among the blocks); or a
 * `{chorus}` ([onChorusRepeated]).
 */
@Stable
internal class VisualAddActions(
    val onAdded: (after: Int?, addition: PartAddition) -> Unit,
    val onChangeAddedBefore: (block: Int, setting: SongBlockContent.Change.Setting) -> Unit,
    val onSectionAdded: (after: Int?, environment: String, label: String?) -> Int?,
    val onChorusRepeated: (after: Int) -> Unit,
)
