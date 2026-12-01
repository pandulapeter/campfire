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
import com.pandulapeter.campfire.presentation.ui.state.editor.WholePageOffer

/** The cards under the editor's bar offering to rewrite the text: [WholePageBanner] and [ChordLinesAboveBanner]. */
@Composable
internal fun ColumnScope.EditorBanners(
    wholePage: WholePageOffer,
    text: State<String>,
    textFieldState: TextFieldState,
    contentPadding: PaddingValues,
    isCompact: Boolean,
    isUnderToolbar: Boolean,
) {
    WholePageBanner(wholePage, contentPadding, isCompact = isCompact, isUnderToolbar = isUnderToolbar)
    ChordLinesAboveBanner(text, textFieldState, contentPadding, isCompact = isCompact, isUnderToolbar = isUnderToolbar)
}
