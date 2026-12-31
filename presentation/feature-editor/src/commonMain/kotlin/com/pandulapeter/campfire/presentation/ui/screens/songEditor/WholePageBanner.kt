/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_keep_cropped
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cropped
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cut
import com.pandulapeter.campfire.presentation.resources.song_editor_use_whole_page
import com.pandulapeter.campfire.presentation.ui.state.editor.WholePageOffer

/**
 * **Use the whole page**, under the editor's bar while [offer] stands: a new song from a page whose clutter the import
 * cropped, saying so where the page model read only part of it (`WholePageOffer.cutAfterLines`). It is there from the
 * editor's first frame, since the offer is made as the editor opens, and slides away once used or dismissed.
 */
@Composable
internal fun ColumnScope.WholePageBanner(
    offer: WholePageOffer,
    onUse: () -> Unit,
    contentPadding: PaddingValues,
    songRoom: TextUnit,
    isCompact: Boolean,
    isUnderToolbar: Boolean,
) {
    val wholePageDraft by offer.wholePageDraft.collectAsStateWithLifecycle()
    val cutAfterLines by offer.cutAfterLines.collectAsStateWithLifecycle()
    SongOffer(
        isOffered = wholePageDraft != null,
        text = cutAfterLines?.let { pluralTextResource(Res.plurals.song_editor_page_cut, it, it.grouped()) } ?: stringResource(Res.string.song_editor_page_cropped),
        action = stringResource(Res.string.song_editor_use_whole_page),
        onAction = onUse,
        dismissal = stringResource(Res.string.song_editor_keep_cropped),
        onDismiss = offer::dismiss,
        contentPadding = contentPadding,
        songRoom = songRoom,
        isCompact = isCompact,
        isUnderToolbar = isUnderToolbar,
    )
}
