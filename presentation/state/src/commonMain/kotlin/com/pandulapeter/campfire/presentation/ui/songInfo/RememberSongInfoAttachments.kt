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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.dialogs.SongEditTarget
import com.pandulapeter.campfire.presentation.ui.platform.LocalFilePicker
import com.pandulapeter.campfire.presentation.ui.state.songText.SongMetadataEditing
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.library.AttachmentKind
import com.pandulapeter.campfire.presentation.ui.platform.rememberFileOpener
import com.pandulapeter.campfire.presentation.ui.state.songText.SongAttachmentEditing

/**
 * What the About the song sheet shows of a song's attachments: which this device holds, and opening one with the app the
 * system picks, under the name its row shows (`SongAttachmentEditing.open`), and outside read only mode adding the file of
 * one it lacks, or removing it from [song]. Null while [isEnabled] is false (the
 * Features switch), which leaves their group out.
 */
@Composable
internal fun rememberSongInfoAttachments(
    songAttachmentEditing: SongAttachmentEditing,
    songMetadataEditing: SongMetadataEditing,
    song: Song,
    target: SongEditTarget,
    isReadOnly: Boolean,
    isEnabled: Boolean,
): SongInfoAttachments? {
    val fileSizes by songAttachmentEditing.fileSizes.collectAsStateWithLifecycle()
    val opener = rememberFileOpener()
    val filePicker = LocalFilePicker.current
    val latestSong by rememberUpdatedState(song)
    val kindLabels = AttachmentKind.entries.associateWith { attachmentKindLabel(it) }
    return remember(songAttachmentEditing, songMetadataEditing, target, fileSizes, opener, filePicker, kindLabels, isReadOnly, isEnabled) {
        if (!isEnabled) return@remember null
        val nameOf = { attachment: ChordProAttachment ->
            attachment.name?.takeIf { it.isNotBlank() } ?: kindLabels.getValue(AttachmentKind.of(attachment.source))
        }
        SongInfoAttachments(
            fileSizes = fileSizes.orEmpty(),
            onOpen = { attachment -> songAttachmentEditing.open(attachment = attachment, name = nameOf(attachment), opener = opener) },
            onAddMissing = { attachment: ChordProAttachment ->
                songAttachmentEditing.addMissing(target = target, missing = attachment, pickAttachment = filePicker::pickAttachment)
            }.takeUnless { isReadOnly },
            onRemoveMissing = { attachment: ChordProAttachment ->
                songMetadataEditing.showRemoveAttachmentDialog(song = latestSong, target = target, attachment = attachment, name = nameOf(attachment))
            }.takeUnless { isReadOnly },
        )
    }
}
