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
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.unit.TextUnit
import com.pandulapeter.campfire.presentation.ui.state.editor.WholePageOffer

/**
 * The cards under the editor's bar offering to rewrite the text: [WholePageBanner] and [ChordLinesAboveBanner].
 * [onWholePageAskedAbout] asks before the whole page takes the place of a text changed since it opened.
 */
@Composable
internal fun ColumnScope.EditorBanners(
    wholePage: WholePageOffer,
    onWholePageAskedAbout: () -> Unit,
    text: State<String>,
    textFieldState: TextFieldState,
    contentPadding: PaddingValues,
    songRoom: TextUnit,
    isCompact: Boolean,
    isUnderToolbar: Boolean,
) {
    WholePageBanner(
        offer = wholePage,
        onUse = { if (wholePage.isAsRead(textFieldState.text.toString())) wholePage.use() else onWholePageAskedAbout() },
        contentPadding = contentPadding,
        songRoom = songRoom,
        isCompact = isCompact,
        isUnderToolbar = isUnderToolbar,
    )
    ChordLinesAboveBanner(text, textFieldState, contentPadding, songRoom, isCompact = isCompact, isUnderToolbar = isUnderToolbar)
}
