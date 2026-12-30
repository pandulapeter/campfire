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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_warning
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_add
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_missing
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.ui.components.controls.LabeledControlRow
import com.pandulapeter.campfire.presentation.ui.components.formattedSize
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.readAs
import com.pandulapeter.campfire.presentation.ui.components.scaled
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import org.jetbrains.compose.resources.painterResource

/**
 * One attachment of a song: the file's icon and its name, a press opening it ([SongInfoAttachments.onOpen]). One whose file
 * is not on this device is in the error color, and a press offers to add the file or to remove it from the song (disabled
 * in read only mode).
 *
 * @param isCompact Whether it is only as wide as its name ([SongInfoButtonsRow]) rather than a row across the sheet, which
 *   also has room for the file's size, or for the words saying that it is missing.
 */
@Composable
internal fun SongInfoAttachmentButton(
    attachment: ChordProAttachment,
    info: SongInfoAttachments,
    fontScale: Float,
    isCompact: Boolean = false,
) {
    val size = info.fileSizes?.get(attachment.source)
    if (size == null && info.fileSizes != null) {
        MissingAttachmentButton(attachment = attachment, info = info, fontScale = fontScale, isCompact = isCompact)
    } else {
        AttachmentButton(
            attachment = attachment,
            detail = size?.let { formattedSize(it) }.orEmpty(),
            fontScale = fontScale,
            isCompact = isCompact,
            onClick = info.onOpen.takeIf { size != null }?.let { onOpen -> { onOpen(attachment) } },
        )
    }
}

/** The button of an attachment whose file is not on this device, its menu adding the file or removing it from the song. */
@Composable
private fun MissingAttachmentButton(
    attachment: ChordProAttachment,
    info: SongInfoAttachments,
    fontScale: Float,
    isCompact: Boolean,
) = OverflowMenu(
    modifier = if (isCompact) Modifier else Modifier.fillMaxWidth(),
    button = { open ->
        AttachmentButton(
            attachment = attachment,
            detail = stringResource(Res.string.song_details_attachment_missing),
            fontScale = fontScale,
            isCompact = isCompact,
            isMissing = true,
            onClick = open.takeIf { info.onAddMissing != null },
        )
    },
) { select ->
    CampfireMenuItem(
        text = stringResource(Res.string.song_details_attachment_add),
        leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_add), contentDescription = null) },
        onClick = { select { info.onAddMissing?.invoke(attachment) } },
    )
    CampfireMenuItem(
        text = stringResource(Res.string.song_file_remove),
        leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_delete), contentDescription = null) },
        onClick = { select { info.onRemoveMissing?.invoke(attachment) } },
    )
}

@Composable
private fun AttachmentButton(
    attachment: ChordProAttachment,
    detail: String,
    fontScale: Float,
    isCompact: Boolean,
    isMissing: Boolean = false,
    onClick: (() -> Unit)?,
) = OutlinedButton(
    modifier = (if (isCompact) Modifier.widthIn(max = LINK_BUTTON_MAX_WIDTH * fontScale) else Modifier.fillMaxWidth().withTouchTargetSlack(fontScale))
        .heightIn(min = songInfoLinkRowHeight(fontScale)),
    enabled = onClick != null,
    onClick = { onClick?.invoke() },
    colors = if (isMissing) ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.outlinedButtonColors(),
    contentPadding = PaddingValues(start = 12.dp * fontScale, top = 6.dp * fontScale, end = 16.dp * fontScale, bottom = 6.dp * fontScale),
) {
    Icon(
        // The words saying so stand beside the name where there is room for them.
        modifier = Modifier.padding(end = 8.dp * fontScale).size(ATTACHMENT_ICON_SIZE * fontScale).readAs(detail.takeIf { isMissing && isCompact }),
        painter = if (isMissing) painterResource(Res.drawable.ic_warning) else attachmentIcon(attachment),
        contentDescription = null,
    )
    val name = @Composable {
        Text(
            text = attachmentLabel(attachment),
            style = MaterialTheme.typography.labelLarge.scaled(fontScale),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (isCompact) {
        name()
    } else {
        // At a large text size the words after the name would leave it no room, so they go under it.
        LabeledControlRow(
            modifier = Modifier.weight(1f),
            label = name,
            gap = 8.dp * fontScale,
            // A size may cut a long file name, but words saying that a file is missing have to leave enough to tell which.
            ellipsizedLabelMinWidth = if (isMissing) null else with(LocalDensity.current) { ATTACHMENT_NAME_MIN_WIDTH.toDp() } * fontScale,
            controls = {
                val style = MaterialTheme.typography.labelMedium.scaled(fontScale)
                Text(text = detail, style = style, autoSize = style.fontSize.shrinkToFit(), maxLines = 1)
            },
        )
    }
}

/** About three letters of a name and the ellipsis after them, which is enough of it beside its size. */
private val ATTACHMENT_NAME_MIN_WIDTH = 36.sp

private val ATTACHMENT_ICON_SIZE = 18.dp
