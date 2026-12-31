/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.pandulapeter.campfire.data.model.importing.ImportPlan
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.onboarding_next
import com.pandulapeter.campfire.presentation.resources.onboarding_start_playing
import com.pandulapeter.campfire.presentation.resources.scales
import com.pandulapeter.campfire.presentation.resources.setlists
import com.pandulapeter.campfire.presentation.resources.setlists_actions
import com.pandulapeter.campfire.presentation.resources.setlists_edit_details
import com.pandulapeter.campfire.presentation.resources.settings
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_playing
import com.pandulapeter.campfire.presentation.resources.song_details_dock_open_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_duration
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.presentation.resources.song_editor_page_cropped
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_create_song
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.songs_new_song
import com.pandulapeter.campfire.presentation.resources.tools
import com.pandulapeter.campfire.presentation.resources.tuner
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * A chord among a chord picker's roots, qualities, or basses ([name] as it is drawn, `B♭m7`): a choice of its group, never
 * one of the picker's Suggestions, which name chords too. A picker draws its names in a left-to-right isolate.
 */
internal fun pickerChord(name: String) = hasText(name.isolatedLeftToRight()) and isSelectable()

/** A chord among a chord picker's Suggestions, a button rather than a choice. */
internal fun suggestedChord(name: String) = hasText(name.isolatedLeftToRight()) and hasClickAction() and !isSelectable()

/**
 * Taps the node [matcher] finds as a finger does, which leaves no pointer hovering over the screen to draw a highlight,
 * scrolled into view first where it is in something that scrolls: a tap at a point outside the window reaches nothing,
 * and a row added to a sheet pushes the controls under it there.
 */
internal fun AppTestScope.tap(matcher: SemanticsMatcher) {
    // What has just come up takes a press for the second of a double tap.
    if (onAllNodes(matcher and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()) mainClock.advanceTimeBy(DOUBLE_TAP_MILLIS)
    scrollIntoView(matcher)
    onNode(matcher).performTouchInput { click() }
    waitForIdle()
}

/** Scrolls what [matcher] finds into view where it is in something that scrolls, such as a row of the dock that does. */
internal fun AppTestScope.scrollIntoView(matcher: SemanticsMatcher) {
    if (onAllNodes(matcher and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty()) onNode(matcher).performScrollTo()
}

/**
 * Opens Settings on the category named [category], from its list or its pane, whichever the window has: the only things of
 * that name that scroll, as the navigation's items (the Backing screen's is one) do not.
 */
internal fun AppTestScope.openSettingsCategory(category: String) {
    tap(hasText(string(Res.string.settings)) and hasClickAction())
    waitForIdle()
    // Left open by an earlier visit, a category's page is in the list's place, and in a wide window may have rows of that name.
    if (runOnIdle { viewModel.navigator.settingsCategory } != null) pressBack()
    waitForIdle()
    val item = onAllNodes(hasText(category) and hasClickAction() and hasAnyAncestor(hasScrollAction())).onFirst()
    item.performScrollTo()
    item.performTouchInput { click() }
    waitForIdle()
}

/** Flips the switch named [title] of the Settings page on screen, scrolled into view first: the last rows start under the navigation bar. */
internal fun AppTestScope.flipSwitch(title: StringResource) {
    val switch = onNode(hasText(string(title)) and isToggleable())
    switch.performScrollTo()
    switch.performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
}

/** Flips the switch named [title] on Settings' Features page from a main screen, and goes back there. */
internal fun AppTestScope.flipFeature(title: StringResource) {
    openSettingsCategory(string(Res.string.settings_features))
    flipSwitch(title)
    repeat(2) { pressBack() }
}

/**
 * Picks the Preferences sheet's Chords page: its button names the page only to accessibility
 * services while another is picked, and is the one choice of that name in a group.
 */
internal fun AppTestScope.openChordsPreferences() =
    tap(hasContentDescription(string(Res.string.chords)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))

internal fun AppTestScope.openSong() = tap(hasText(RISING_SUN_TITLE) and hasClickAction())

/** Opens the Playing sheet of the song on screen from its key chip in the app bar, which is pressed to open it. */
internal fun AppTestScope.openPlayingSheet() = tap(opensPlayingSheet())

/** The app bar's key chip, the one control whose press is said as opening the Playing sheet. */
internal fun AppTestScope.opensPlayingSheet() = SemanticsMatcher("opens the Playing sheet") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.song_details_dock_open_playing)
}

/**
 * Opens the Tempo sheet of the song on screen from its tempo chip in the dock, pressed on its number and beats, a quarter
 * of the way in: its centre may be play and stop's, which a narrow window's tall chip gives half of it.
 */
internal fun AppTestScope.openTempoSheet() {
    onNode(opensTempoSheet()).performTouchInput { click(Offset(width / 4f, centerY)) }
    waitForIdle()
}

/** The dock's tempo chip's number, the one control whose press is said as opening the Tempo sheet. */
internal fun AppTestScope.opensTempoSheet() = SemanticsMatcher("opens the Tempo sheet") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == string(Res.string.song_details_dock_open_tempo)
}

internal fun AppTestScope.openEditor() {
    openSong()
    tap(hasContentDescription(string(Res.string.songs_actions)))
    tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
}

/**
 * Scrolls the editor's Visual page past the song's title and artist, for a test about the song under them that presses at
 * places of the window: a phone's first screen holds little more than the two and the styles.
 */
internal fun AppTestScope.scrollPastSongHeading() {
    val lines = hasClickLabel(string(Res.string.song_details_metadata_edit))
    waitUntil(timeoutMillis = 10_000) { onAllNodes(lines).fetchSemanticsNodes().size == 2 }
    val height = onAllNodes(lines).fetchSemanticsNodes().sumOf { it.size.height }
    onNode(hasScrollAction() and hasAnyDescendant(lines) and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        .performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy -> scrollBy(0f, height.toFloat()).let {} }
    waitForIdle()
}

internal fun AppTestScope.openAboutTheSong() {
    openSong()
    tap(hasText(RISING_SUN_TITLE, substring = true) and hasClickAction())
}

/**
 * Opens one of the About the song sheet's groups by the label its click is announced with. The click is the group's
 * action rather than a tap at its middle, where the Links group has its links, which a tap would open instead.
 */
internal fun AppTestScope.openAboutTheSongTile(clickLabel: StringResource) {
    openAboutTheSong()
    onNode(hasClickLabel(string(clickLabel))).performSemanticsAction(SemanticsActions.OnClick)
    waitForIdle()
}

internal fun hasClickLabel(label: String) = SemanticsMatcher("is clicked to $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

internal fun AppTestScope.openSongMetadata() {
    openAboutTheSong()
    tap(hasText(string(Res.string.song_details_duration), substring = true) and hasClickAction())
    keyboardHeight = KEYBOARD_HEIGHT
}

internal fun AppTestScope.openCoverSearch() {
    openAboutTheSong()
    tap(hasClickAction() and hasAnyAncestor(hasText(string(Res.string.song_details_duration), substring = true)))
    keyboardHeight = KEYBOARD_HEIGHT
}

internal fun AppTestScope.openNewSong() {
    tap(hasContentDescription(string(Res.string.songs_new_song)))
    tap(hasText(string(Res.string.songs_create_song)) and hasClickAction())
    keyboardHeight = KEYBOARD_HEIGHT
}

internal fun AppTestScope.openSetlistDetails() {
    tap(hasText(string(Res.string.setlists)) and hasClickAction())
    tap(hasContentDescription(string(Res.string.setlists_actions)))
    tap(hasText(string(Res.string.setlists_edit_details)) and hasClickAction())
    keyboardHeight = KEYBOARD_HEIGHT
}

/** Opens the Scales tab of a phone, behind the Tools item of its navigation bar. */
internal fun AppTestScope.openScales() {
    tap(hasText(string(Res.string.tools)) and hasClickAction())
    // The family row's "Scales" title is not clickable, so the click action picks the button.
    tap(toolButton(string(Res.string.scales)))
}

/** Opens the Chords tab of a phone, behind the Tools item of its navigation bar. */
internal fun AppTestScope.openChords() {
    tap(hasText(string(Res.string.tools)) and hasClickAction())
    tap(toolButton(string(Res.string.chords)))
}

/** Opens the Tuner tab of a phone, behind the Tools item of its navigation bar. */
internal fun AppTestScope.openTuner() {
    tap(hasText(string(Res.string.tools)) and hasClickAction())
    tap(toolButton(string(Res.string.tuner)))
}

/** Opens the Backing tab from its item of the navigation bar or rail, beside Settings' Backing category where that shows too. */
internal fun AppTestScope.openBacking() {
    val items = onAllNodes(hasText(string(Res.string.backing)) and hasClickAction())
    items[items.fetchSemanticsNodes().withIndex().maxBy { it.value.boundsInRoot.top }.index].performTouchInput { click() }
    waitForIdle()
}

/** A tool's button among the tools, which shows its name only while selected and is named by its description otherwise. */
private fun toolButton(name: String) = (hasText(name) or hasContentDescription(name)) and hasClickAction()

/** Turns the onboarding of a first run with Next until its last page, the one Start playing finishes it from. */
internal fun AppTestScope.openOnboardingLastPage() {
    val startPlaying = hasText(string(Res.string.onboarding_start_playing)) and hasClickAction()
    repeat(MAX_ONBOARDING_PAGES) {
        if (onAllNodes(startPlaying).fetchSemanticsNodes().isNotEmpty()) return
        tap(hasText(string(Res.string.onboarding_next)) and hasClickAction())
    }
    error("The onboarding did not reach Start playing in $MAX_ONBOARDING_PAGES pages.")
}

internal const val RISING_SUN_TITLE = "House of the Rising Sun"
internal const val DATED_SETLIST = "campfire_tests-an_evening_by_the_fire.setlist.json"

/** A phone keyboard's height, which leaves a 360 by 640 dp phone the 330 dp the sheets' pinned height is budgeted for. */
internal val KEYBOARD_HEIGHT = 310.dp

/** More pages than the onboarding has with every one of them shown, so that a Next that does nothing fails rather than loops. */
private const val MAX_ONBOARDING_PAGES = 10

private const val DOUBLE_TAP_MILLIS = 600L

/** Opens the editor on [text] as a pasted page the import cropped to it does, its title selected, offering [wholePage]. */
internal fun AppTestScope.openCroppedPage(text: String, wholePage: String, title: String) {
    val song = ImportPlan.SongEntry(
        fileName = "cropped.cho",
        text = text,
        status = ImportPlan.Status.NEW,
        sourceFileName = "Pasted.txt",
        wholePageText = wholePage,
        pageTitle = title,
    )
    runOnIdle { viewModel.viewModelScope.launch { viewModel.editorSession.openNewSongEditor(song, suggestion = null) } }
    waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(string(Res.string.song_editor_page_cropped))).fetchSemanticsNodes().isNotEmpty() }
}

/** What the editor's text field holds. */
internal fun AppTestScope.editedText() = onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text
