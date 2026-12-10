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
import androidx.compose.ui.graphics.painter.Painter
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_image
import com.pandulapeter.campfire.presentation.resources.ic_scale_notes
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_picture
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.visual_content_grid
import com.pandulapeter.campfire.presentation.resources.visual_content_other
import org.jetbrains.compose.resources.painterResource

/** What a player calls content of [kind] the Visual pane does not edit ([VisualOtherContent]). */
@Composable
internal fun otherContentNameOf(kind: SongBlockContent.Kind) = stringResource(
    when (kind) {
        SongBlockContent.Kind.TAB -> Res.string.song_editor_section_tab
        SongBlockContent.Kind.SHEET_MUSIC -> Res.string.song_editor_section_abc
        SongBlockContent.Kind.PICTURE -> Res.string.song_details_attachment_picture
        SongBlockContent.Kind.GRID -> Res.string.visual_content_grid
        SongBlockContent.Kind.OTHER -> Res.string.visual_content_other
    },
)

/** The icon the app has for content of [kind], where it has one. */
@Composable
internal fun otherContentIconOf(kind: SongBlockContent.Kind): Painter? = when (kind) {
    SongBlockContent.Kind.SHEET_MUSIC -> painterResource(Res.drawable.ic_scale_notes)
    SongBlockContent.Kind.PICTURE -> painterResource(Res.drawable.ic_image)
    else -> null
}
