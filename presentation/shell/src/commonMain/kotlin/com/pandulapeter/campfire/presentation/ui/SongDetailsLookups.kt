/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui

import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogHost
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.lookup.filledForm

/** Puts the song details lookup up over [dialog], the metadata form, which holds [draft] at the moment. */
internal fun CampfireViewModel.showSongDetailsLookup(
    dialog: DialogType.SongMetadata,
    draft: Map<ChordProMetadataFields.Field, String>,
) = dialogHost.showDialog(
    DialogType.SongDetailsLookup(song = dialog.song, target = dialog.target, values = dialog.values, draft = draft, formFillCount = dialog.fillCount),
)

/**
 * Fills [draft] into the metadata form [dialog] was put up over, which is still open under it and is updated where
 * it is, see [DialogHost.updateUnderlyingDialog]; the lookup then closes as any sheet does, uncovering it.
 */
internal fun CampfireViewModel.fillSongMetadata(dialog: DialogType.SongDetailsLookup, draft: Map<ChordProMetadataFields.Field, String>) =
    dialogHost.updateUnderlyingDialog(dialog.filledForm(draft))
