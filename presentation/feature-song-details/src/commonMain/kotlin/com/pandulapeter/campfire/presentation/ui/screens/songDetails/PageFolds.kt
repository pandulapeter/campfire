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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.foldedSectionsOf
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.RowSnapFlingBehavior
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * How a song page folds: the keys of its sections folded away ([sections]), what folds or unfolds one ([onToggled], none
 * where nothing folds), and whether a section with no name keeps its pill where nothing folds ([headsUnnamedSections]).
 */
internal class PageFolds(
    val sections: Set<String>,
    val onToggled: ((key: String) -> Unit)?,
    val headsUnnamedSections: Boolean,
)

/**
 * The [PageFolds] of [songFileName]'s page. Read only mode keeps an unnamed section's empty pill, so that the song does
 * not move as it is switched; with the fold buttons off ([UserPreferences.areFoldButtonsShown]) it would only be a gap.
 */
@Composable
internal fun rememberPageFolds(
    songFileName: String,
    importPreview: ImportPreviewState?,
    preferencesController: PreferencesController,
    userPreferences: UserPreferences?,
    isPerformanceModeEnabled: Boolean,
    flingBehavior: RowSnapFlingBehavior,
): PageFolds {
    val offersNoFolds = isPerformanceModeEnabled || userPreferences?.areFoldButtonsShown == false
    return PageFolds(
        sections = shownFoldsOf(songFileName, importPreview, userPreferences, offersNoFolds),
        onToggled = rememberFoldToggle(songFileName, importPreview, preferencesController, flingBehavior, offersNoFolds),
        headsUnnamedSections = userPreferences?.areFoldButtonsShown != false,
    )
}

/**
 * The keys of the sections folded away on [songFileName]'s page: none where [offersNoFolds], in performance mode, which
 * shows every section whole and offers no fold ([foldToggleOf] is not handed on), so nothing can go missing on stage, or
 * with the fold buttons switched off ([UserPreferences.areFoldButtonsShown]). The folds saved are kept for when either is
 * switched back.
 */
private fun shownFoldsOf(
    songFileName: String,
    importPreview: ImportPreviewState?,
    userPreferences: UserPreferences?,
    offersNoFolds: Boolean,
) = if (offersNoFolds) {
    emptySet()
} else {
    (importPreview?.folds?.get(songFileName) ?: userPreferences?.foldedSectionsOf(songFileName)).orEmpty()
}

/**
 * What folds or unfolds a section of [songFileName]'s page by its key: in memory for a preview, else in the preferences;
 * none where [offersNoFolds] (performance mode, or the fold buttons switched off). Remembered, so that the page is handed the same callback each time the pager recomposes it
 * and can skip.
 */
@Composable
private fun rememberFoldToggle(
    songFileName: String,
    importPreview: ImportPreviewState?,
    preferencesController: PreferencesController,
    flingBehavior: RowSnapFlingBehavior,
    offersNoFolds: Boolean,
): ((key: String) -> Unit)? = remember(songFileName, importPreview, preferencesController, flingBehavior, offersNoFolds) {
    foldToggleOf(songFileName, importPreview, preferencesController, flingBehavior).takeUnless { offersNoFolds }
}

/** What folds or unfolds a section of [songFileName]'s page by its key: in memory for a preview, else in the preferences. */
private fun foldToggleOf(
    songFileName: String,
    importPreview: ImportPreviewState?,
    preferencesController: PreferencesController,
    flingBehavior: RowSnapFlingBehavior,
): (key: String) -> Unit = { key ->
    flingBehavior.onFolding()
    if (importPreview != null) {
        importPreview.toggleFold(pageFileName = songFileName, key = key)
    } else {
        preferencesController.toggleSectionFold(songFileName = songFileName, key = key)
    }
}
