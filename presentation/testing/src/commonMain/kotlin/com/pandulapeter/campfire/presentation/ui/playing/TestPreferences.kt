/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/** Preferences with every feature on and nothing set, for a test to copy what it is about into. */
fun testPreferences() = UserPreferences(
    isPerformanceModeEnabled = false,
    shouldShowArchivedSetlists = false,
    areChordsEnabled = true,
    areSetlistsEnabled = true,
    isMetronomeEnabled = true,
    fontScale = UserPreferences.DEFAULT_FONT_SCALE,
    sortingMode = SortingMode.BY_TITLE,
    setlistSortingMode = SetlistSortingMode.BY_DATE,
    uiMode = UiMode.SYSTEM_DEFAULT,
    themeColor = UserPreferences.ThemeColor.CAMPFIRE,
    isAppIconThemed = true,
    isCoverArtEnabled = true,
    shouldNumberSections = true,
    language = AppLanguage.SYSTEM_DEFAULT,
    chordSpelling = UserPreferences.ChordSpelling.Default,
    transpositions = emptyMap(),
    foldedSections = emptyMap(),
    tagMatchMode = MatchMode.ANY,
    languageMatchMode = MatchMode.ANY,
    tagSortingMode = LabelSortingMode.BY_USAGE,
    languageSortingMode = LabelSortingMode.BY_USAGE,
)
