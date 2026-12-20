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

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.ChordSpelling
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.SortingMode
import com.pandulapeter.campfire.screenshots.Setting
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.combinedWindows
import com.pandulapeter.campfire.screenshots.on
import com.pandulapeter.campfire.screenshots.preference
import com.pandulapeter.campfire.screenshots.setting
import com.pandulapeter.campfire.screenshots.switch

/** The app's main screens as one combination of [mainScreensSettings] shows them. */
internal data class MainScreens(
    val preferences: UserPreferences,
    val window: TestWindow = TestWindow.PHONE,
    val textScale: Float = 1f,
)

/** Everything that changes what the main screens, the editor, and the Preferences sheet show or let be reached. */
internal val mainScreensSettings: List<Setting<MainScreens>> get() = surroundings + mainScreensPreferences.map { setting ->
    setting.on<MainScreens>({ it.preferences }) { copy(preferences = it) }
}

private val surroundings: List<Setting<MainScreens>> = listOf(
    setting("window", combinedWindows.keys.toList()) { copy(window = combinedWindows.getValue(it)) },
    setting("text scale", listOf(1f, 2f)) { copy(textScale = it) },
)

private val mainScreensPreferences: List<Setting<UserPreferences>> = listOf(
    preference(UserPreferences::language, AppLanguage.ENGLISH, AppLanguage.HEBREW, AppLanguage.GERMAN) { copy(language = it) },
    preference(UserPreferences::instrument, Instrument.GUITAR, Instrument.KEYBOARD, Instrument.VIOLIN) { copy(instrument = it) },
    setting("chordSpelling", listOf(Notation.STANDARD, Notation.LATIN, Notation.ROMAN), setOf(UserPreferences::chordSpelling.name)) {
        copy(chordSpelling = ChordSpelling.Default.copy(notation = it))
    },
    switch(UserPreferences::areSongsEnabled) { copy(areSongsEnabled = it) },
    switch(UserPreferences::areSetlistsEnabled) { copy(areSetlistsEnabled = it) },
    switch(UserPreferences::areBackingTracksEnabled) { copy(areBackingTracksEnabled = it) },
    switch(UserPreferences::isMetronomeEnabled) { copy(isMetronomeEnabled = it) },
    switch(UserPreferences::isDockMetronomeEnabled) { copy(isDockMetronomeEnabled = it) },
    switch(UserPreferences::isTunerEnabled) { copy(isTunerEnabled = it) },
    switch(UserPreferences::isChordLibraryEnabled) { copy(isChordLibraryEnabled = it) },
    switch(UserPreferences::areScalesEnabled) { copy(areScalesEnabled = it) },
    switch(UserPreferences::areChordsEnabled) { copy(areChordsEnabled = it) },
    switch(UserPreferences::isPerformanceModeEnabled) { copy(isPerformanceModeEnabled = it) },
    switch(UserPreferences::isCoverArtEnabled) { copy(isCoverArtEnabled = it) },
    switch(UserPreferences::shouldShowArchivedSetlists) { copy(shouldShowArchivedSetlists = it) },
    switch(UserPreferences::isRandomPicksEnabled) { copy(isRandomPicksEnabled = it) },
    preference(UserPreferences::sortingMode, SortingMode.BY_TITLE, SortingMode.BY_ARTIST) { copy(sortingMode = it) },
    preference(UserPreferences::setlistSortingMode, SetlistSortingMode.BY_DATE, SetlistSortingMode.BY_TITLE) { copy(setlistSortingMode = it) },
)
