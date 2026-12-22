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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorPlayersButton
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor

/**
 * What stands after the Visual pane's last part: the same gap as over every part ([AddBetweenParts]), its Add offering a
 * section, a note, a picture after [pictureAfter], a tab, sheet music, or bars after the last part, but no change, which
 * at the song's end would change nothing. In the song editor ([LocalWritingFor]) its quick buttons' Who it’s for stands
 * under it, the same button, since the Visual pane has no quick buttons: who the parts added (here, in a part's sheet, a
 * note) are written for.
 */
@Composable
internal fun SongEnd(
    metadata: ChordProMetadata,
    pictureAfter: () -> Int,
    onSectionAdded: (environment: String, label: String?) -> Unit,
    onChorusRepeated: (() -> Unit)?,
    onAdded: (PartAddition) -> Unit,
) = Column(modifier = Modifier.fillMaxWidth()) {
    AddBetweenParts(
        metadata = metadata,
        pictureAfter = pictureAfter,
        isChangeOffered = false,
        onSectionAdded = onSectionAdded,
        onChorusRepeated = onChorusRepeated,
        onAdded = onAdded,
    )
    LocalWritingFor.current?.let { EditorPlayersButton(writingFor = it) }
}
