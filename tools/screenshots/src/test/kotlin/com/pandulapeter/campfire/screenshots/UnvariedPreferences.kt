/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * The preferences no combination varies, each with why it needs none. A new preference is put here or among a screen's
 * settings (`songDetailsSettings`, `mainScreensSettings`), as `PreferencesClassedTest` checks.
 */
internal val unvariedPreferences = mapOf(
    // Colors alone, which move nothing (`DarkThemeContrastTest`, `AccentColorFlowTest`).
    UserPreferences::uiMode to "a color",
    UserPreferences::themeColor to "a color",
    UserPreferences::accentColor to "a color",
    UserPreferences::backgroundWarmth to "a color",
    UserPreferences::tagColors to "a color",
    UserPreferences::isAppIconThemed to "the icon outside the app (`AccentColorFlowTest`, `AppIconColorTest`)",
    // Switches of what leaves the device, or of a sheet's one row, hiding nothing else.
    UserPreferences::isSongDetailsLookupEnabled to "a button of the Edit song details form (`SongDetailsLookupSwitchTest`)",
    UserPreferences::isPictureLinkDownloadEnabled to "what an import downloads",
    UserPreferences::isPageLinkLoadingEnabled to "what an import reads (`PagesFromLinksSwitchTest`)",
    UserPreferences::isUpdateCheckEnabled to "whether the website is asked (`UpdatePromptFlowTest`)",
    UserPreferences::areDrawingsEnabled to "strokes over the lyrics and an entry of the song's menu (`SongDrawingTest`)",
    UserPreferences::isAudienceScreenEnabled to "an entry of the song's menu (`AudienceScreenTest`)",
    UserPreferences::audienceSettings to "the audience's screen, no layout of the app's (`AudienceScreenTest`)",
    UserPreferences::isAttachmentsEnabled to "a group of the About the song sheet and a button of the editor (`AttachmentsSwitchTest`)",
    UserPreferences::areTooltipsEnabled to "what a hover shows (`TooltipTest`)",
    UserPreferences::midiDevices to "a page of Settings, an entry of the song's menu, and its sheet (`MidiFlowTest`)",
    UserPreferences::midiOutputs to "which devices have that entry (`MidiFlowTest`)",
    UserPreferences::midiNumbers to "what that sheet's fields hold (`MidiFlowTest`)",
    // Heard or seen only while something plays, whose own tests vary them.
    UserPreferences::shouldAutoScrollThroughSetlist to "a playing column (`AutoScrollTest`)",
    UserPreferences::isAutoScrollLeadInEnabled to "a playing column (`AutoScrollTest`)",
    UserPreferences::autoScrollSpeeds to "a playing column's pace",
    UserPreferences::beatLevels to "a click's accents",
    UserPreferences::metronomeSettings to "how the click sounds",
    UserPreferences::tunerSettings to "how the tuner listens",
    UserPreferences::backingMixer to "how the backing sounds",
    UserPreferences::backingCountInBars to "how the backing starts",
    UserPreferences::printSettings to "the PDF (`PrintLayoutTest`)",
    // Which of the same controls holds what, or what a sheet's drawing says.
    UserPreferences::tunings to "a name on the instrument card, cut short by design",
    UserPreferences::toolCapo to "a fret on the Chords and the Scales tabs (`ToolCapoLineTest`)",
    UserPreferences::areScaleNoteNamesShown to "the dots of a scale sheet's neck",
    UserPreferences::chordVoicings to "which shape a diagram draws",
    UserPreferences::foldedSections to "a song's own folds (`SectionFoldTest`)",
    UserPreferences::tagMatchMode to "which songs a filter leaves",
    UserPreferences::languageMatchMode to "which songs a filter leaves",
    UserPreferences::tagSortingMode to "the order of the filter's chips",
    UserPreferences::languageSortingMode to "the order of the filter's chips",
    UserPreferences::isEditorVisualShown to "the editor's pane (`EditorPreferencesTest`)",
    // What the app remembers of itself rather than what somebody chose.
    UserPreferences::isRandomPicksQuestionAnswered to "a question asked once",
    UserPreferences::randomPicksSeed to "the last draw",
    UserPreferences::isChordNamesChosen to "a question asked once (`AskForChordNamesOnceTest`)",
    UserPreferences::seenWhatsNewVersions to "a sheet shown once",
    UserPreferences::isOnboardingPending to "a screen shown once",
    UserPreferences::demoLibraryContentHashes to "what was planted",
    UserPreferences::sharedLinkImports to "what was imported",
    UserPreferences::followedLinks to "what is followed",
    UserPreferences::settledFollowedKeys to "what sync knows of it",
    UserPreferences::songOpens to "a count",
    UserPreferences::isSpreadTheWordShown to "a note shown once",
    UserPreferences::isChristmasCardDismissed to "a card closed once",
    UserPreferences::isBackingOfferDismissed to "a card closed once",
    UserPreferences::isMetronomePlayed to "a halo shown once",
    UserPreferences::isBackingPlayed to "a halo shown once",
    UserPreferences::isSongBackingPlayed to "a halo shown once",
    UserPreferences::updateCheck to "what the website answered",
    UserPreferences::isImportUnfinished to "a note shown once",
    UserPreferences::preferenceSync to "what the devices share (`PreferenceSyncFlowTest`)",
).mapKeys { it.key.name }
