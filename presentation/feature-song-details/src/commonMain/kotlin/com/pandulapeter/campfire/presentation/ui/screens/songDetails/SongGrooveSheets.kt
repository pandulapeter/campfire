/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable

/** The sheets of a section's groove: its picker ([SongGroovePickerHost]) and the groove sheet it opens ([SongGrooveSheetHost]). */
@Composable
internal fun SongGrooveSheets(controls: SongBackingControls?, holders: SongDetailsHolders) {
    SongGroovePickerHost(controls, holders.backingGrooves, holders.songSectionGrooves)
    SongGrooveSheetHost(controls, holders.backingGrooves, holders.songSectionGrooves, holders.songTextStore, holders.metronomeController)
}
