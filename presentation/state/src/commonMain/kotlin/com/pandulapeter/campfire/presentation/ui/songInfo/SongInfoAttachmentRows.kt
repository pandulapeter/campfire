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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment

/**
 * The song's attachments, one full-width row each in the file's order, drawn like [SongInfoLinkButtons] (an outlined
 * button inside a tile whose every other spot opens the attachments' editor) and as tall as one: the file's icon, its
 * name, and its size, a press opening it ([SongInfoAttachments.onOpen]). One whose file is not on this device says so
 * in place of the size, and a press offers to add the file or to remove it from the song (disabled in read only mode).
 */
@Composable
internal fun SongInfoAttachmentRows(
    attachments: List<ChordProAttachment>,
    info: SongInfoAttachments,
    fontScale: Float,
) = Column(modifier = Modifier.fillMaxWidth().withoutTouchTargetSlack(fontScale)) {
    attachments.forEach { attachment ->
        SongInfoAttachmentButton(attachment = attachment, info = info, fontScale = fontScale)
    }
}
