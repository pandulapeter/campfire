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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.edit.ChordProExtra
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.print_extras_backing_description
import com.pandulapeter.campfire.presentation.resources.print_extras_images
import com.pandulapeter.campfire.presentation.resources.settings_drawings
import com.pandulapeter.campfire.presentation.resources.song_details_info_attachments
import com.pandulapeter.campfire.presentation.resources.songs_tags
import com.pandulapeter.campfire.presentation.ui.components.checklist.CheckboxListItem
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage

/**
 * What the songs' own files are exported with, a ticked box for each of the [offered] extras they hold, and under them what
 * the choice makes of the file: [keptNote] while it holds them all, [leftOutNote] once any of them is [leftOut].
 */
@Composable
internal fun ExtrasOptions(
    offered: Set<ChordProExtra>,
    leftOut: Set<ChordProExtra>,
    keptNote: String,
    leftOutNote: String,
    onLeftOut: (Set<ChordProExtra>) -> Unit,
) {
    ChordProExtra.entries.filter { it in offered }.forEach { extra ->
        CheckboxListItem(
            title = stringResource(extra.label),
            description = if (extra == ChordProExtra.BACKING) stringResource(Res.string.print_extras_backing_description) else null,
            isChecked = extra !in leftOut,
            onCheckedChange = { isKept -> onLeftOut(if (isKept) leftOut - extra else leftOut + extra) },
        )
    }
    AnimatedContent(
        targetState = if (leftOut.isEmpty()) keptNote else leftOutNote,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { SettingsMessage(text = it, isAnnounced = true) }
}

private val ChordProExtra.label
    get() = when (this) {
        ChordProExtra.TAGS -> Res.string.songs_tags
        ChordProExtra.IMAGES -> Res.string.print_extras_images
        ChordProExtra.ATTACHMENTS -> Res.string.song_details_info_attachments
        ChordProExtra.DRAWINGS -> Res.string.settings_drawings
        ChordProExtra.BACKING -> Res.string.backing
    }
