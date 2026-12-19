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

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.ui.chart.AddHereLine

/**
 * The gap over a part of the Visual pane, or after the song's last ([isChangeOffered] false there, where a change would
 * change nothing): the chart's plus on a hairline ([AddHereLine]), opening Add ([AddMenu]) for what goes right there, a
 * section ([onSectionAdded], [onChorusRepeated]) and, but over the song's first part and after its last
 * ([isChangeOffered]), a tempo, time signature, or key change holding from there on too.
 */
@Composable
internal fun AddBetweenParts(
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    isChangeOffered: Boolean,
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    onAdded: (PartAddition) -> Unit,
) = AddHereLine { button ->
    AddMenu(
        metadata = metadata,
        pictureAfter = pictureAfter,
        onAdded = onAdded,
        isChangeOffered = isChangeOffered,
        onSectionAdded = onSectionAdded,
        onChorusRepeated = onChorusRepeated,
        button = button,
    )
}
