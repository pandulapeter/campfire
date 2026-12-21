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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * Which of the tools song details has: its click in the dock ([isMetronomeEnabled]), the tuner at all ([isTunerEnabled]:
 * the Playing sheet's, the U key's, and the instrument card's or the menu's), the tuner in the dock's instrument card
 * wherever the card is shown ([isTunerInCard]), and a song's backing ([isBackingEnabled]): its grids' play and style chips.
 */
internal data class SongDetailsTools(
    val isMetronomeEnabled: Boolean,
    val isTunerEnabled: Boolean,
    val isTunerInCard: Boolean,
    val isBackingEnabled: Boolean,
) {
    /**
     * Whether the song's menu holds the tuner, the dock showing its instrument card or not ([hasInstrumentCard]): only
     * where the card does not hold it, so that the screen offers it once (the Playing sheet aside, behind the key chip),
     * and wherever the card is not shown whatever the Dock's switch says, so that it is never out of reach.
     */
    fun isTunerInMenu(hasInstrumentCard: Boolean) = isTunerEnabled && !(isTunerInCard && hasInstrumentCard)

    /**
     * Whether the song's menu holds the way to the Tempo sheet: only where the dock draws its metronome panel
     * ([hasMetronomePanel]), whose stepper stands in the tempo chip's place, so that nothing there opens the sheet but
     * the panel's own pill, shown only while the tempo is not the file's (`DockTempoFilePill`). Never in read only mode
     * ([isReadOnly]), where the sheet would write an override.
     */
    fun isTempoInMenu(hasMetronomePanel: Boolean, isReadOnly: Boolean) = isMetronomeEnabled && hasMetronomePanel && !isReadOnly

    /** What the song's menu holds of them, see [isTunerInMenu] and [isTempoInMenu]. */
    fun inMenu(hasInstrumentCard: Boolean, hasMetronomePanel: Boolean, isReadOnly: Boolean) =
        SongMenuTools(hasTuner = isTunerInMenu(hasInstrumentCard), hasTempo = isTempoInMenu(hasMetronomePanel, isReadOnly))
}

/** Which tools the song's menu holds, because the dock does not open them ([SongDetailsTools.inMenu]). */
internal data class SongMenuTools(val hasTuner: Boolean, val hasTempo: Boolean)

/**
 * The tools of song details under [userPreferences]: the Metronome feature less what the Song page's Dock section leaves
 * out of this screen alone (the tab keeps it), and the Tuner feature, in the dock's instrument card where the Dock
 * section's Tuner switch puts it, else in the song's menu, and the Backing tracks feature's backing; never an import
 * preview's, which has no tuner, nor its backing, its song not being the library's to change until Import.
 */
internal fun songDetailsToolsOf(userPreferences: UserPreferences?, isImportPreview: Boolean): SongDetailsTools {
    val isTunerEnabled = userPreferences?.isTunerEnabled != false && !isImportPreview
    return SongDetailsTools(
        isMetronomeEnabled = userPreferences?.isMetronomeEnabled != false && userPreferences?.isDockMetronomeEnabled != false,
        isTunerEnabled = isTunerEnabled,
        isTunerInCard = isTunerEnabled && userPreferences?.isDockTunerEnabled != false,
        isBackingEnabled = userPreferences?.areBackingTracksEnabled != false && !isImportPreview,
    )
}
