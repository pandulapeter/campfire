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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.chordpro.model.ChordProLink
import androidx.compose.ui.unit.dp

/**
 * A song's [links] and then its [attachments], each in the file's order, as the About the song sheet's own buttons in one
 * line, for a place beside the song rather than in its sheet. What scrolls it is the caller's.
 */
@Composable
fun SongInfoButtonsRow(
    modifier: Modifier = Modifier,
    links: List<ChordProLink>,
    attachments: List<ChordProAttachment>,
    info: SongInfoAttachments?,
    onOpenLink: (String) -> Unit,
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    links.forEach { link ->
        SongInfoLinkButton(link = link, fontScale = 1f, onClick = { onOpenLink(link.url) })
    }
    if (info != null) {
        attachments.forEach { attachment ->
            SongInfoAttachmentButton(attachment = attachment, info = info, fontScale = 1f, isCompact = true)
        }
    }
}
