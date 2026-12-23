/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.export

import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.share_plays_differently
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_save
import com.pandulapeter.campfire.presentation.resources.share_drawings
import com.pandulapeter.campfire.presentation.resources.share_drawings_description
import com.pandulapeter.campfire.presentation.resources.share_save_qr_code
import com.pandulapeter.campfire.presentation.resources.share_stop
import com.pandulapeter.campfire.presentation.ui.components.ActionListItem
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import org.jetbrains.compose.resources.painterResource

/**
 * What the Link format offers besides making and copying the link. A song played another way than its file has it says
 * that its link does not carry that, before it is shared too, with the way to write it into the file
 * ([onMoveToSongFile], null where there is nothing to write), and one drawn on, whether [link] carries the drawings. Once
 * there is a link, its QR code saved as a picture folds out under it, with the end of the share, which asks first, where it
 * is the user's own.
 */
@Composable
internal fun LinkOptions(
    link: LinkExport?,
    onMoveToSongFile: (() -> Unit)?,
) = Column {
    AnimatedVisibility(onMoveToSongFile != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        ActionListItem(
            modifier = Modifier.padding(top = 8.dp),
            title = stringResource(Res.string.song_details_overrides_move),
            description = stringResource(Res.string.share_plays_differently),
            icon = painterResource(Res.drawable.ic_attachment_document),
            isEmphasized = false,
            onClick = { onMoveToSongFile?.invoke() },
        )
    }
    link?.drawings?.let { drawings ->
        AnimatedVisibility(drawings.isOffered && link.isConnected, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            SwitchListItem(
                modifier = Modifier.padding(top = 8.dp),
                title = stringResource(Res.string.share_drawings),
                description = stringResource(Res.string.share_drawings_description),
                isChecked = drawings.isIncluded,
                isEnabled = drawings.isEnabled,
                onCheckedChange = drawings.onIncluded,
            )
        }
    }
    AnimatedVisibility(link?.hasLink == true, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(Modifier.padding(top = 8.dp)) {
            ActionListItem(
                title = stringResource(Res.string.share_save_qr_code),
                icon = painterResource(Res.drawable.ic_save),
                isEmphasized = false,
                onClick = { link?.onSaveQrCode?.invoke() },
            )
            if (link?.isShared == true) {
                ActionListItem(
                    title = stringResource(Res.string.share_stop),
                    icon = painterResource(Res.drawable.ic_delete),
                    isEmphasized = false,
                    onClick = { link.isStopAsked = true },
                )
            }
        }
    }
}
