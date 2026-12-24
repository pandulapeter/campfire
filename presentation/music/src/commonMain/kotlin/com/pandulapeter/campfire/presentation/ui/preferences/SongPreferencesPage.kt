/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.metronome
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds
import com.pandulapeter.campfire.presentation.resources.settings_chord_backgrounds_description
import com.pandulapeter.campfire.presentation.resources.settings_chord_change_lines
import com.pandulapeter.campfire.presentation.resources.settings_chord_change_lines_description
import com.pandulapeter.campfire.presentation.resources.settings_chord_diagrams
import com.pandulapeter.campfire.presentation.resources.settings_chord_diagrams_description
import com.pandulapeter.campfire.presentation.resources.settings_show_chords
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline
import com.pandulapeter.campfire.presentation.resources.settings_show_chords_inline_description
import com.pandulapeter.campfire.presentation.resources.settings_dock_metronome_description
import com.pandulapeter.campfire.presentation.resources.settings_dock_tuner_description
import com.pandulapeter.campfire.presentation.resources.settings_group_dock
import com.pandulapeter.campfire.presentation.resources.settings_chords_description
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.settings_auto_scroll_lead_in
import com.pandulapeter.campfire.presentation.resources.settings_bold_lyrics
import com.pandulapeter.campfire.presentation.resources.settings_bold_lyrics_description
import com.pandulapeter.campfire.presentation.resources.settings_auto_scroll_lead_in_description
import com.pandulapeter.campfire.presentation.resources.settings_auto_scroll_through_setlist
import com.pandulapeter.campfire.presentation.resources.settings_auto_scroll_through_setlist_description
import com.pandulapeter.campfire.presentation.resources.settings_confirm_next_song
import com.pandulapeter.campfire.presentation.resources.settings_confirm_next_song_description
import com.pandulapeter.campfire.presentation.resources.page_turn_column
import com.pandulapeter.campfire.presentation.resources.page_turn_page
import com.pandulapeter.campfire.presentation.resources.settings_group_sections
import com.pandulapeter.campfire.presentation.resources.settings_group_song_page
import com.pandulapeter.campfire.presentation.resources.settings_collapsible_sections
import com.pandulapeter.campfire.presentation.resources.settings_collapsible_sections_description
import com.pandulapeter.campfire.presentation.resources.settings_chord_distance_description
import com.pandulapeter.campfire.presentation.resources.settings_line_spacing_description
import com.pandulapeter.campfire.presentation.resources.settings_number_sections
import com.pandulapeter.campfire.presentation.resources.settings_number_sections_description
import com.pandulapeter.campfire.presentation.resources.settings_page_turn
import com.pandulapeter.campfire.presentation.resources.settings_page_turn_description
import com.pandulapeter.campfire.presentation.resources.settings_scale_suggestions
import com.pandulapeter.campfire.presentation.resources.settings_scale_suggestions_description
import com.pandulapeter.campfire.presentation.resources.settings_song_layout
import com.pandulapeter.campfire.presentation.resources.settings_song_layout_description
import com.pandulapeter.campfire.presentation.resources.settings_title_links
import com.pandulapeter.campfire.presentation.resources.settings_title_links_description
import com.pandulapeter.campfire.presentation.resources.song_layout_continuous
import com.pandulapeter.campfire.presentation.resources.song_layout_pages
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.preferences.ChordDistanceSlider
import com.pandulapeter.campfire.presentation.ui.components.preferences.LineSpacingSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.AnimatedSettingsRow
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSection
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection
import com.pandulapeter.campfire.presentation.ui.state.PreferencesController

/**
 * The Preferences' Song page, the same in Settings and in the song details screen's sheet, which opens on it: first a
 * song's layout ([ReadingSection]), pages or one column that scrolls by itself, the one choice here that changes how
 * the page is used rather than what is on it, and so a segmented control rather than one more switch, with how pages
 * are turned under it while they are picked, or the lead-in before one column scrolls while that is; then whether a
 * reader sees the chords at all, and how they are drawn ([ChordsSection]; how they are named is the Chords page's);
 * then what the dock beside the song holds ([DockSection]), its diagrams right under the chords they are of; then how
 * the song's sections are named and whether they fold ([SectionsSection]); then how a setlist moves on to its next song
 * ([SetlistsSection]); last what of the song an audience sees, on a screen of its own ([AudienceSection]).
 * Each only hides; a row another preference or a Feature makes irrelevant is hidden, its value kept (`FeatureRows.kt`).
 *
 * @param isAudienceScreenSupported Whether an audience screen can be shown from where the page is open.
 */
@Composable
fun SongPreferencesPage(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
    isAudienceScreenSupported: Boolean,
) {
    ReadingSection(userPreferences = userPreferences, preferencesController = preferencesController)
    ChordsSection(userPreferences = userPreferences, preferencesController = preferencesController)
    AnimatedVisibility(
        visible = isDockSectionShown(userPreferences),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        DockSection(userPreferences = userPreferences, preferencesController = preferencesController)
    }
    SectionsSection(userPreferences = userPreferences, preferencesController = preferencesController)
    // With no setlists nothing moves on to a next song, so the section goes with its heading.
    AnimatedVisibility(
        visible = isSetlistsSectionShown(userPreferences),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SetlistsSection(userPreferences = userPreferences, preferencesController = preferencesController)
    }
    AnimatedVisibility(
        visible = isAudienceSectionShown(userPreferences, isAudienceScreenSupported),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        AudienceSection(userPreferences = userPreferences, preferencesController = preferencesController)
    }
}

/** How a song is laid out and turned, how far apart its lines are, whether they are bold, and whether its links stand beside its title. */
@Composable
private fun ReadingSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.settings_group_song_page)) {
    SettingsSubsection(
        title = stringResource(Res.string.settings_song_layout),
        description = stringResource(Res.string.settings_song_layout_description),
    ) {
        SegmentedChoice(
            options = listOf(
                SongLayout.PAGES to stringResource(Res.string.song_layout_pages),
                SongLayout.CONTINUOUS to stringResource(Res.string.song_layout_continuous),
            ),
            selected = userPreferences?.songLayout,
            onSelected = preferencesController::setSongLayout,
        )
    }
    // Only pages are turned, so the choice of how is there only while they are picked.
    AnimatedVisibility(
        visible = userPreferences?.songLayout != SongLayout.CONTINUOUS,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SettingsSubsection(
            title = stringResource(Res.string.settings_page_turn),
            description = stringResource(Res.string.settings_page_turn_description),
        ) {
            SegmentedChoice(
                options = listOf(
                    PageTurn.PAGE to stringResource(Res.string.page_turn_page),
                    PageTurn.COLUMN to stringResource(Res.string.page_turn_column),
                ),
                selected = userPreferences?.pageTurn,
                onSelected = preferencesController::setPageTurn,
            )
        }
    }
    // Only one column scrolls by itself, so its lead-in is there only while it is picked, as Turn by is for pages.
    AnimatedVisibility(
        visible = userPreferences?.songLayout == SongLayout.CONTINUOUS,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SwitchListItem(
            title = stringResource(Res.string.settings_auto_scroll_lead_in),
            description = stringResource(Res.string.settings_auto_scroll_lead_in_description),
            isChecked = userPreferences?.isAutoScrollLeadInEnabled != false,
            onCheckedChange = preferencesController::setAutoScrollLeadInEnabled,
        )
    }
    LineSpacingSlider(
        lineSpacing = userPreferences?.lineSpacing ?: 0,
        description = stringResource(Res.string.settings_line_spacing_description),
        onLineSpacingChanged = preferencesController::setLineSpacing,
    )
    SwitchListItem(
        title = stringResource(Res.string.settings_bold_lyrics),
        description = stringResource(Res.string.settings_bold_lyrics_description),
        isChecked = userPreferences?.areLyricsBold == true,
        onCheckedChange = preferencesController::setLyricsBold,
    )
    // Shown however narrow the window is: a phone turned on its side has the room, and a row that came and went with the
    // window would be looked for in vain.
    SwitchListItem(
        title = stringResource(Res.string.settings_title_links),
        description = stringResource(Res.string.settings_title_links_description),
        isChecked = userPreferences?.areTitleLinksShown != false,
        onCheckedChange = preferencesController::setTitleLinksShown,
    )
}

/** Whether a song's chords are shown, and how they are drawn: the rows after the first are gone with what they draw. */
@Composable
private fun ChordsSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.chords)) {
    SwitchListItem(
        title = stringResource(Res.string.settings_show_chords),
        description = stringResource(Res.string.settings_chords_description),
        isChecked = userPreferences?.areChordsEnabled != false,
        onCheckedChange = preferencesController::setChordsEnabled,
    )
    AnimatedSettingsRow(isVisible = areChordRowsShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_show_chords_inline),
            description = stringResource(Res.string.settings_show_chords_inline_description),
            isChecked = userPreferences?.areChordsShownInline == true,
            onCheckedChange = preferencesController::setChordsShownInline,
        )
    }
    // Drawn wherever the chords are, so gone with them alone.
    AnimatedSettingsRow(isVisible = areChordRowsShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_chord_backgrounds),
            description = stringResource(Res.string.settings_chord_backgrounds_description),
            isChecked = userPreferences?.areChordBackgroundsShown == true,
            onCheckedChange = preferencesController::setChordBackgroundsShown,
        )
    }
    // Gone with either of Show chords and Show chords inline.
    AnimatedSettingsRow(isVisible = areRowsOfChordsOverWordsShown(userPreferences)) {
        ChordDistanceSlider(
            chordDistance = userPreferences?.chordDistance ?: 0,
            description = stringResource(Res.string.settings_chord_distance_description),
            onChordDistanceChanged = preferencesController::setChordDistance,
        )
    }
    AnimatedSettingsRow(isVisible = areRowsOfChordsOverWordsShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_chord_change_lines),
            description = stringResource(Res.string.settings_chord_change_lines_description),
            isChecked = userPreferences?.areChordChangeLinesShown == true,
            onCheckedChange = preferencesController::setChordChangeLinesShown,
        )
    }
}

/** How a song's sections are named, and whether they can be folded. */
@Composable
private fun SectionsSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.settings_group_sections)) {
    SwitchListItem(
        title = stringResource(Res.string.settings_number_sections),
        description = stringResource(Res.string.settings_number_sections_description),
        isChecked = userPreferences?.shouldNumberSections == true,
        onCheckedChange = preferencesController::setSectionNumberingEnabled,
    )
    SwitchListItem(
        title = stringResource(Res.string.settings_collapsible_sections),
        description = stringResource(Res.string.settings_collapsible_sections_description),
        isChecked = userPreferences?.areFoldButtonsShown != false,
        onCheckedChange = preferencesController::setFoldButtonsShown,
    )
}

/**
 * How a setlist moves from one song to the next: whether a step past a song's end first names the next one, and whether a
 * song scrolling by itself keeps scrolling into it. With the Setlists feature off the section goes with its heading
 * ([isSetlistsSectionShown]).
 */
@Composable
private fun SetlistsSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.setlists)) {
    // Every layout steps on to the next song of a setlist, so the switch stays whichever is picked.
    SwitchListItem(
        title = stringResource(Res.string.settings_confirm_next_song),
        description = stringResource(Res.string.settings_confirm_next_song_description),
        isChecked = userPreferences?.shouldConfirmNextSong != false,
        onCheckedChange = preferencesController::setNextSongConfirmationEnabled,
    )
    // Only one column scrolls by itself, so the switch is there only while it is picked, as Lead-in before scrolling is.
    AnimatedSettingsRow(isVisible = userPreferences?.songLayout == SongLayout.CONTINUOUS) {
        SwitchListItem(
            title = stringResource(Res.string.settings_auto_scroll_through_setlist),
            description = stringResource(Res.string.settings_auto_scroll_through_setlist_description),
            isChecked = userPreferences?.shouldAutoScrollThroughSetlist != false,
            onCheckedChange = preferencesController::setAutoScrollThroughSetlistEnabled,
        )
    }
}

/**
 * What song details' dock holds, every switch that adds to it in one place: the diagrams of a song's chords and its scale
 * suggestions (each also in the PDF), its click, and the tuner in its instrument card. A switch whose Feature is off (the
 * Scales, the Metronome, the Tuner), or whose chords are (but the click's, and the scale suggestions' while the Chords
 * tab is on), is hidden, fading and folding away (`FeatureRows.kt`); with no row left, the section goes with its heading
 * ([isDockSectionShown]). The app bar's key chip has no switch: it is the only way to the transposition and the capo.
 */
@Composable
private fun DockSection(
    userPreferences: UserPreferences?,
    preferencesController: PreferencesController,
) = SettingsSection(title = stringResource(Res.string.settings_group_dock)) {
    AnimatedSettingsRow(isVisible = areChordRowsShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_chord_diagrams),
            description = stringResource(Res.string.settings_chord_diagrams_description),
            isChecked = userPreferences?.areChordDiagramsEnabled != false,
            onCheckedChange = preferencesController::setChordDiagramsEnabled,
        )
    }
    // A suggestion is read off a song's chords or a Chords tab's chord and opens a scale's sheet (`isScaleSuggestionsSwitchShown`).
    AnimatedSettingsRow(isVisible = isScaleSuggestionsSwitchShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.settings_scale_suggestions),
            description = stringResource(Res.string.settings_scale_suggestions_description),
            isChecked = userPreferences?.areScaleSuggestionsEnabled != false,
            onCheckedChange = preferencesController::setScaleSuggestionsEnabled,
        )
    }
    AnimatedSettingsRow(isVisible = isDockMetronomeSwitchShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.metronome),
            description = stringResource(Res.string.settings_dock_metronome_description),
            isChecked = userPreferences?.isDockMetronomeEnabled != false,
            onCheckedChange = preferencesController::setDockMetronomeEnabled,
        )
    }
    AnimatedSettingsRow(isVisible = isDockTunerSwitchShown(userPreferences)) {
        SwitchListItem(
            title = stringResource(Res.string.tuner),
            description = stringResource(Res.string.settings_dock_tuner_description),
            isChecked = userPreferences?.isDockTunerEnabled != false,
            onCheckedChange = preferencesController::setDockTunerEnabled,
        )
    }
}
