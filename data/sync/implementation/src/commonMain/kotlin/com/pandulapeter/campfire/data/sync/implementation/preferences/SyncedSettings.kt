/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.preferences

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.CHORD_NAMES
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.COLORS
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.DOCK
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.FEATURES
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.INSTRUMENT
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.LANGUAGE
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.LIGHT_OR_DARK
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.METRONOME_AND_BACKING
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.PDF
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.SONG_CONTENTS
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.SONG_LAYOUT
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.SORTING
import com.pandulapeter.campfire.data.model.preferences.PreferenceCategory.TEXT
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Accidentals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.ThemeColor
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.takesAccent

/** Every preference of every [PreferenceCategory], and the only place that says which is in which. */
internal object SyncedSettings {

    /** Stands for no accent of its own, since a missing value says nothing. */
    private const val NO_ACCENT = "none"

    val all: List<SyncedSetting<*>> = listOf(
        choice(LANGUAGE, "language", AppLanguage.entries, { it.id }, { it.language }) { copy(language = it) },
        choice(COLORS, "theme", ThemeColor.entries, { it.id }, { it.themeColor }) { copy(themeColor = it) },
        choice(
            category = COLORS,
            key = "accent",
            entries = ThemeColor.entries.filter { it.takesAccent }.map { it.id } + NO_ACCENT,
            idOf = { it },
            get = { it.accentColor?.id ?: NO_ACCENT },
            set = { id -> copy(accentColor = ThemeColor.entries.firstOrNull { it.id == id }) },
        ),
        number(COLORS, "warmth", 0..UserPreferences.MAX_BACKGROUND_WARMTH, { it.backgroundWarmth }) { copy(backgroundWarmth = it) },
        flag(COLORS, "themedAppIcon", { it.isAppIconThemed }) { copy(isAppIconThemed = it) },
        choice(LIGHT_OR_DARK, "mode", UiMode.entries, { it.id }, { it.uiMode }) { copy(uiMode = it) },
        flag(LIGHT_OR_DARK, "lightAudienceScreen", { it.audienceSettings.isLight }) {
            copy(audienceSettings = audienceSettings.copy(isLight = it))
        },
        flag(FEATURES, "songs", { it.areSongsEnabled }) { copy(areSongsEnabled = it) },
        flag(FEATURES, "setlists", { it.areSetlistsEnabled }) { copy(areSetlistsEnabled = it) },
        flag(FEATURES, "backingTracks", { it.areBackingTracksEnabled }) { copy(areBackingTracksEnabled = it) },
        flag(FEATURES, "metronome", { it.isMetronomeEnabled }) { copy(isMetronomeEnabled = it) },
        flag(FEATURES, "tuner", { it.isTunerEnabled }) { copy(isTunerEnabled = it) },
        flag(FEATURES, "chords", { it.isChordLibraryEnabled }) { copy(isChordLibraryEnabled = it) },
        flag(FEATURES, "scales", { it.areScalesEnabled }) { copy(areScalesEnabled = it) },
        flag(FEATURES, "randomPicks", { it.isRandomPicksEnabled }) { copy(isRandomPicksEnabled = it) },
        flag(FEATURES, "attachments", { it.isAttachmentsEnabled }) { copy(isAttachmentsEnabled = it) },
        flag(FEATURES, "drawings", { it.areDrawingsEnabled }) { copy(areDrawingsEnabled = it) },
        flag(FEATURES, "audienceScreen", { it.isAudienceScreenEnabled }) { copy(isAudienceScreenEnabled = it) },
        flag(FEATURES, "songDetailsLookup", { it.isSongDetailsLookupEnabled }) { copy(isSongDetailsLookupEnabled = it) },
        flag(FEATURES, "coverArt", { it.isCoverArtEnabled }) { copy(isCoverArtEnabled = it) },
        flag(FEATURES, "pictureLinks", { it.isPictureLinkDownloadEnabled }) { copy(isPictureLinkDownloadEnabled = it) },
        flag(FEATURES, "pageLinks", { it.isPageLinkLoadingEnabled }) { copy(isPageLinkLoadingEnabled = it) },
        flag(FEATURES, "tooltips", { it.areTooltipsEnabled }) { copy(areTooltipsEnabled = it) },
        choice(SORTING, "songs", SortingMode.entries, { it.id }, { it.sortingMode }) { copy(sortingMode = it) },
        choice(SORTING, "setlists", SetlistSortingMode.entries, { it.id }, { it.setlistSortingMode }) { copy(setlistSortingMode = it) },
        choice(SORTING, "tags", LabelSortingMode.entries, { it.id }, { it.tagSortingMode }) { copy(tagSortingMode = it) },
        choice(SORTING, "languages", LabelSortingMode.entries, { it.id }, { it.languageSortingMode }) { copy(languageSortingMode = it) },
        choice(SORTING, "tagMatch", MatchMode.entries, { it.id }, { it.tagMatchMode }) { copy(tagMatchMode = it) },
        choice(SORTING, "languageMatch", MatchMode.entries, { it.id }, { it.languageMatchMode }) { copy(languageMatchMode = it) },
        choice(SONG_LAYOUT, "layout", SongLayout.entries, { it.id }, { it.songLayout }) { copy(songLayout = it) },
        choice(SONG_LAYOUT, "pageTurn", PageTurn.entries, { it.id }, { it.pageTurn }) { copy(pageTurn = it) },
        flag(SONG_LAYOUT, "leadIn", { it.isAutoScrollLeadInEnabled }) { copy(isAutoScrollLeadInEnabled = it) },
        flag(SONG_LAYOUT, "confirmNextSong", { it.shouldConfirmNextSong }) { copy(shouldConfirmNextSong = it) },
        flag(SONG_LAYOUT, "scrollThroughSetlist", { it.shouldAutoScrollThroughSetlist }) { copy(shouldAutoScrollThroughSetlist = it) },
        number(TEXT, "lineSpacing", LineSpacing.MIN..LineSpacing.MAX, { it.lineSpacing }) { copy(lineSpacing = it) },
        number(TEXT, "chordDistance", ChordDistance.MIN..ChordDistance.MAX, { it.chordDistance }) { copy(chordDistance = it) },
        flag(TEXT, "boldLyrics", { it.areLyricsBold }) { copy(areLyricsBold = it) },
        flag(SONG_CONTENTS, "chords", { it.areChordsEnabled }) { copy(areChordsEnabled = it) },
        flag(SONG_CONTENTS, "chordsInline", { it.areChordsShownInline }) { copy(areChordsShownInline = it) },
        flag(SONG_CONTENTS, "chordChangeLines", { it.areChordChangeLinesShown }) { copy(areChordChangeLinesShown = it) },
        flag(SONG_CONTENTS, "chordBackgrounds", { it.areChordBackgroundsShown }) { copy(areChordBackgroundsShown = it) },
        flag(SONG_CONTENTS, "numberedSections", { it.shouldNumberSections }) { copy(shouldNumberSections = it) },
        flag(SONG_CONTENTS, "collapsibleSections", { it.areFoldButtonsShown }) { copy(areFoldButtonsShown = it) },
        flag(SONG_CONTENTS, "titleLinks", { it.areTitleLinksShown }) { copy(areTitleLinksShown = it) },
        flag(SONG_CONTENTS, "audienceChords", { it.audienceSettings.areChordsShown }) {
            copy(audienceSettings = audienceSettings.copy(areChordsShown = it))
        },
        flag(SONG_CONTENTS, "audienceSectionNames", { it.audienceSettings.areSectionNamesShown }) {
            copy(audienceSettings = audienceSettings.copy(areSectionNamesShown = it))
        },
        flag(SONG_CONTENTS, "audienceWordlessSections", { it.audienceSettings.areWordlessSectionsShown }) {
            copy(audienceSettings = audienceSettings.copy(areWordlessSectionsShown = it))
        },
        flag(SONG_CONTENTS, "audienceTitle", { it.audienceSettings.isTitleShown }) {
            copy(audienceSettings = audienceSettings.copy(isTitleShown = it))
        },
        flag(SONG_CONTENTS, "audiencePlayedSection", { it.audienceSettings.isPlayedSectionHighlighted }) {
            copy(audienceSettings = audienceSettings.copy(isPlayedSectionHighlighted = it))
        },
        flag(DOCK, "chordDiagrams", { it.areChordDiagramsEnabled }) { copy(areChordDiagramsEnabled = it) },
        flag(DOCK, "scaleSuggestions", { it.areScaleSuggestionsEnabled }) { copy(areScaleSuggestionsEnabled = it) },
        flag(DOCK, "metronome", { it.isDockMetronomeEnabled }) { copy(isDockMetronomeEnabled = it) },
        flag(DOCK, "tuner", { it.isDockTunerEnabled }) { copy(isDockTunerEnabled = it) },
        choice(CHORD_NAMES, "notation", Notation.entries, { it.id }, { it.chordSpelling.notation }) { copy(chordSpelling = chordSpelling.copy(notation = it)) },
        choice(CHORD_NAMES, "accidentals", Accidentals.entries, { it.id }, { it.chordSpelling.accidentals }) { copy(chordSpelling = chordSpelling.copy(accidentals = it)) },
        choice(CHORD_NAMES, "underCapo", ChordNames.entries, { it.id }, { it.chordNames }) { copy(chordNames = it) },
        flag(CHORD_NAMES, "capoKeepsKey", { it.capoKeepsKey }) { copy(capoKeepsKey = it) },
        flag(CHORD_NAMES, "degrees", { it.areChordDegreesEnabled }) { copy(areChordDegreesEnabled = it) },
        choice(INSTRUMENT, "instrument", Instrument.entries, { it.id }, { it.instrument }) { copy(instrument = it) },
        ids(INSTRUMENT, "tunings", { it.tunings }) { copy(tunings = it) },
        number(INSTRUMENT, "referencePitch", TunerSettings.REFERENCE_PITCH_RANGE, { it.tunerSettings.referencePitch }) {
            copy(tunerSettings = tunerSettings.copy(referencePitch = it))
        },
        id(METRONOME_AND_BACKING, "sound", { it.metronomeSettings.soundId }) { copy(metronomeSettings = metronomeSettings.copy(soundId = it)) },
        id(METRONOME_AND_BACKING, "subdivision", { it.metronomeSettings.subdivisionId }) { copy(metronomeSettings = metronomeSettings.copy(subdivisionId = it)) },
        flag(METRONOME_AND_BACKING, "visualBeat", { it.metronomeSettings.isVisualBeatEnabled }) { copy(metronomeSettings = metronomeSettings.copy(isVisualBeatEnabled = it)) },
        flag(METRONOME_AND_BACKING, "hapticBeat", { it.metronomeSettings.isHapticBeatEnabled }) { copy(metronomeSettings = metronomeSettings.copy(isHapticBeatEnabled = it)) },
        flag(METRONOME_AND_BACKING, "changeOnNextBar", { it.metronomeSettings.isChangeOnNextBar }) { copy(metronomeSettings = metronomeSettings.copy(isChangeOnNextBar = it)) },
        idLists(METRONOME_AND_BACKING, "beatLevels", { it.metronomeSettings.beatLevels }) { copy(metronomeSettings = metronomeSettings.copy(beatLevels = it)) },
        number(METRONOME_AND_BACKING, "countInBars", BackingCountIn.BARS, { it.backingCountInBars }) { copy(backingCountInBars = it) },
        choice(PDF, "paper", PrintSettings.Paper.entries, { it.id }, { it.printSettings.paper }) { copy(printSettings = printSettings.copy(paper = it)) },
        number(PDF, "fontSize", PrintSettings.FONT_SIZE_RANGE, { it.printSettings.fontSize }) { copy(printSettings = printSettings.copy(fontSize = it)) },
        number(PDF, "lineSpacing", LineSpacing.MIN..LineSpacing.MAX, { it.printSettings.lineSpacing }) { copy(printSettings = printSettings.copy(lineSpacing = it)) },
        number(PDF, "chordDistance", ChordDistance.MIN..ChordDistance.MAX, { it.printSettings.chordDistance }) { copy(printSettings = printSettings.copy(chordDistance = it)) },
        number(PDF, "marginMm", PrintSettings.MARGIN_MM_RANGE, { it.printSettings.marginMm }) { copy(printSettings = printSettings.copy(marginMm = it)) },
        number(PDF, "columns", 1..PrintSettings.MAX_COLUMNS, { it.printSettings.columns }) { copy(printSettings = printSettings.copy(columns = it)) },
        number(PDF, "overviewColumns", 1..PrintSettings.MAX_COLUMNS, { it.printSettings.overviewColumns }) { copy(printSettings = printSettings.copy(overviewColumns = it)) },
        flag(PDF, "isLandscape", { it.printSettings.isLandscape }) { copy(printSettings = printSettings.copy(isLandscape = it)) },
        flag(PDF, "showChords", { it.printSettings.showChords }) { copy(printSettings = printSettings.copy(showChords = it)) },
        flag(PDF, "showChordsInline", { it.printSettings.showChordsInline }) { copy(printSettings = printSettings.copy(showChordsInline = it)) },
        flag(PDF, "showChordBackgrounds", { it.printSettings.showChordBackgrounds }) { copy(printSettings = printSettings.copy(showChordBackgrounds = it)) },
        flag(PDF, "showChordChangeLines", { it.printSettings.showChordChangeLines }) { copy(printSettings = printSettings.copy(showChordChangeLines = it)) },
        flag(PDF, "showTabs", { it.printSettings.showTabs }) { copy(printSettings = printSettings.copy(showTabs = it)) },
        flag(PDF, "showSheetMusic", { it.printSettings.showSheetMusic }) { copy(printSettings = printSettings.copy(showSheetMusic = it)) },
        flag(PDF, "showChordDiagrams", { it.printSettings.showChordDiagrams }) { copy(printSettings = printSettings.copy(showChordDiagrams = it)) },
        flag(PDF, "showChordDegrees", { it.printSettings.showChordDegrees }) { copy(printSettings = printSettings.copy(showChordDegrees = it)) },
        flag(PDF, "showScales", { it.printSettings.showScales }) { copy(printSettings = printSettings.copy(showScales = it)) },
        flag(PDF, "showKey", { it.printSettings.showKey }) { copy(printSettings = printSettings.copy(showKey = it)) },
        flag(PDF, "showTempo", { it.printSettings.showTempo }) { copy(printSettings = printSettings.copy(showTempo = it)) },
        flag(PDF, "showSectionNumbers", { it.printSettings.showSectionNumbers }) { copy(printSettings = printSettings.copy(showSectionNumbers = it)) },
        flag(PDF, "showLyricsBold", { it.printSettings.showLyricsBold }) { copy(printSettings = printSettings.copy(showLyricsBold = it)) },
        flag(PDF, "showComments", { it.printSettings.showComments }) { copy(printSettings = printSettings.copy(showComments = it)) },
        flag(PDF, "showDrawings", { it.printSettings.showDrawings }) { copy(printSettings = printSettings.copy(showDrawings = it)) },
        flag(PDF, "showTitle", { it.printSettings.showTitle }) { copy(printSettings = printSettings.copy(showTitle = it)) },
        flag(PDF, "showMetadata", { it.printSettings.showMetadata }) { copy(printSettings = printSettings.copy(showMetadata = it)) },
        flag(PDF, "showPageNumbers", { it.printSettings.showPageNumbers }) { copy(printSettings = printSettings.copy(showPageNumbers = it)) },
        flag(PDF, "startSongsOnNewPage", { it.printSettings.startSongsOnNewPage }) { copy(printSettings = printSettings.copy(startSongsOnNewPage = it)) },
        flag(PDF, "includeSetlistOverview", { it.printSettings.includeSetlistOverview }) { copy(printSettings = printSettings.copy(includeSetlistOverview = it)) },
        flag(PDF, "includeSongSheets", { it.printSettings.includeSongSheets }) { copy(printSettings = printSettings.copy(includeSongSheets = it)) },
        flag(PDF, "showOverviewDetails", { it.printSettings.showOverviewDetails }) { copy(printSettings = printSettings.copy(showOverviewDetails = it)) },
    )

    private val byCategory = all.groupBy { it.category }

    fun of(category: PreferenceCategory) = byCategory.getValue(category)

    /** What [preferences] hold of [categories], as the folder's document writes it. */
    fun read(preferences: UserPreferences, categories: Collection<PreferenceCategory>) = categories.associateWith { category ->
        of(category).associate { it.key to it.read(preferences) }
    }

    /**
     * What no switch lets a user do and two devices' changes merged can: a PDF of a setlist with neither its running order
     * nor its songs.
     */
    fun repaired(preferences: UserPreferences) = with(preferences.printSettings) {
        if (includeSetlistOverview || includeSongSheets) preferences else preferences.copy(printSettings = copy(includeSongSheets = true))
    }
}
