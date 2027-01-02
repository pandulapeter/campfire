/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.preferences.AudienceSettings
import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.ofTuningId
import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.RandomPicksSeed
import com.pandulapeter.campfire.data.model.preferences.SongOpens
import com.pandulapeter.campfire.data.model.preferences.UpdateCheck
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.data.source.local.implementation.model.BackingChannelDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.MetronomeSettingsDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.PrintSettingsDocument
import com.pandulapeter.campfire.data.source.local.implementation.model.TunerSettingsDocument
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.takesAccent
import com.pandulapeter.campfire.data.source.local.implementation.model.UserPreferencesDocument
import kotlin.math.roundToInt

internal fun UserPreferencesDocument.toModel() = UserPreferences(
    isPerformanceModeEnabled = isPerformanceModeEnabled,
    shouldShowArchivedSetlists = shouldShowArchivedSetlists,
    areChordsEnabled = !isLyricsOnlyModeEnabled,
    areChordsShownInline = areChordsShownInline,
    areSongsEnabled = areSongsEnabled,
    isRandomPicksEnabled = isRandomPicksEnabled,
    isRandomPicksQuestionAnswered = isRandomPicksQuestionAnswered,
    randomPicksSeed = randomPicksSeed?.let { RandomPicksSeed(value = it, drawnAtMillis = randomPicksDrawnAtMillis) },
    areSetlistsEnabled = areSetlistsEnabled,
    isMetronomeEnabled = isMetronomeEnabled,
    isTunerEnabled = isTunerEnabled,
    // A hand edit or a newer version's wider range must not reach the screen as it is: a size of 40 is a column per
    // word. Not a number at all is no size, and is the default.
    fontScale = fontScale.takeIf { it.isFinite() }?.coerceIn(UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE)
        ?: UserPreferences.DEFAULT_FONT_SCALE,
    lineSpacing = lineSpacing.coerceIn(LineSpacing.MIN, LineSpacing.MAX),
    chordDistance = chordDistance.coerceIn(ChordDistance.MIN, ChordDistance.MAX),
    sortingMode = SortingMode.entries.firstOrNull { it.id == sortingMode } ?: SortingMode.BY_ARTIST,
    setlistSortingMode = SetlistSortingMode.entries.firstOrNull { it.id == setlistSortingMode } ?: SetlistSortingMode.BY_DATE,
    uiMode = UiMode.entries.firstOrNull { it.id == uiMode } ?: UiMode.SYSTEM_DEFAULT,
    themeColor = UserPreferences.ThemeColor.entries.firstOrNull { it.id == themeColor } ?: UserPreferences.ThemeColor.CAMPFIRE,
    accentColor = UserPreferences.ThemeColor.entries.firstOrNull { it.takesAccent && it.id == accentColor },
    backgroundWarmth = backgroundWarmth.coerceIn(0, UserPreferences.MAX_BACKGROUND_WARMTH),
    isAppIconThemed = isAppIconThemed,
    areTooltipsEnabled = areTooltipsEnabled,
    isCoverArtEnabled = isCoverArtEnabled,
    isSongDetailsLookupEnabled = isSongDetailsLookupEnabled,
    isPictureLinkDownloadEnabled = isPictureLinkDownloadEnabled,
    isPageLinkLoadingEnabled = isPageLinkLoadingEnabled,
    isUpdateCheckEnabled = isUpdateCheckEnabled,
    isAttachmentsEnabled = isAttachmentsEnabled,
    areDrawingsEnabled = areDrawingsEnabled,
    isAudienceScreenEnabled = isAudienceScreenEnabled,
    audienceSettings = AudienceSettings(
        isLight = isAudienceScreenLight,
        areChordsShown = areAudienceChordsShown,
        areSectionNamesShown = areAudienceSectionNamesShown,
        areWordlessSectionsShown = areAudienceWordlessSectionsShown,
        isTitleShown = isAudienceTitleShown,
        isPlayedSectionHighlighted = isAudiencePlayedSectionHighlighted,
    ),
    shouldNumberSections = shouldNumberSections,
    areFoldButtonsShown = areFoldButtonsShown,
    areChordChangeLinesShown = areChordChangeLinesShown,
    areChordBackgroundsShown = areChordBackgroundsShown,
    areLyricsBold = areLyricsBold,
    songLayout = SongLayout.entries.firstOrNull { it.id == songLayout } ?: SongLayout.PAGES,
    pageTurn = PageTurn.entries.firstOrNull { it.id == pageTurn } ?: PageTurn.PAGE,
    shouldConfirmNextSong = shouldConfirmNextSong,
    shouldAutoScrollThroughSetlist = shouldAutoScrollThroughSetlist,
    isAutoScrollLeadInEnabled = isAutoScrollLeadInEnabled,
    language = AppLanguage.entries.firstOrNull { it.id == language } ?: AppLanguage.SYSTEM_DEFAULT,
    chordSpelling = UserPreferences.ChordSpelling(
        accidentals = UserPreferences.Accidentals.entries.firstOrNull { it.id == accidentals } ?: UserPreferences.Accidentals.ORIGINAL,
        notation = UserPreferences.Notation.entries.firstOrNull { it.id == notation }
            ?: if (isGermanNotationEnabled) UserPreferences.Notation.GERMAN else UserPreferences.Notation.STANDARD,
    ),
    areChordDiagramsEnabled = areChordDiagramsEnabled,
    areChordDegreesEnabled = areChordDegreesEnabled,
    chordNames = ChordNames.entries.firstOrNull { it.id == chordNames } ?: ChordNames.SHAPES,
    isChordNamesChosen = isChordNamesChosen,
    capoKeepsKey = capoKeepsKey,
    isChordLibraryEnabled = isChordLibraryEnabled,
    areScalesEnabled = areScalesEnabled,
    areScaleSuggestionsEnabled = areScaleSuggestionsEnabled,
    isDockMetronomeEnabled = isDockMetronomeEnabled,
    isDockTunerEnabled = isDockTunerEnabled,
    areBackingTracksEnabled = areBackingTracksEnabled,
    backingMixer = BackingMixer(channels = backingMixer.filterKeys { it.isNotBlank() }.mapValues { (_, channel) -> channel.toModel() }),
    backingCountInBars = backingCountInBars.coerceIn(BackingCountIn.BARS),
    isEditorVisualShown = isEditorVisualShown,
    instrument = instrument(),
    tunings = tunings().filterValues { it.isNotBlank() },
    toolCapo = toolCapo.coerceIn(Song.CAPO_RANGE),
    areScaleNoteNamesShown = areScaleNoteNamesShown,
    chordVoicings = chordVoicings.mapValues { (_, shapes) -> shapes.filterValues { it.isNotBlank() } }.filterValues { it.isNotEmpty() },
    transpositions = transpositions,
    tempos = tempos.filterValues { it in MetronomeSettings.TEMPO_RANGE },
    capos = capos.filterValues { it in Song.CAPO_RANGE },
    autoScrollSpeeds = autoScrollSpeeds.filterValues { it in SongLayout.AUTO_SCROLL_SPEED_RANGE },
    beatLevels = beatLevels.mapValues { (_, bySignature) -> bySignature.filterValues { it.isNotEmpty() } }.filterValues { it.isNotEmpty() },
    foldedSections = foldedSections.mapValues { (_, keys) -> keys.toSet() }.filterValues { it.isNotEmpty() },
    midiDevices = midiDevices.mapValues { (_, device) -> device.toModel() },
    midiOutputs = midiOutputs.mapValues { (_, output) -> output.toModel() },
    midiNumbers = midiNumbers.mapValues { (_, byDevice) -> byDevice.filterValues { it.isNotEmpty() } }.filterValues { it.isNotEmpty() },
    tagMatchMode = MatchMode.entries.firstOrNull { it.id == tagMatchMode } ?: MatchMode.ANY,
    languageMatchMode = MatchMode.entries.firstOrNull { it.id == languageMatchMode } ?: MatchMode.ANY,
    tagSortingMode = LabelSortingMode.entries.firstOrNull { it.id == tagSortingMode } ?: LabelSortingMode.BY_USAGE,
    languageSortingMode = LabelSortingMode.entries.firstOrNull { it.id == languageSortingMode } ?: LabelSortingMode.BY_USAGE,
    tagColors = tagColors.filterValues { it.isNotBlank() },
    printSettings = printSettings.toModel(),
    metronomeSettings = metronomeSettings.toModel(),
    tunerSettings = tunerSettings.toModel(),
    seenWhatsNewVersions = seenWhatsNewVersions,
    isOnboardingPending = isOnboardingPending,
    demoLibraryContentHashes = demoLibraryContentHashes.filterValues { it.isNotBlank() },
    sharedLinkImports = sharedLinkImports.filterKeys { it.isNotBlank() }.mapValues { (_, paths) -> paths.filter { it.isNotBlank() } }.filterValues { it.isNotEmpty() },
    followedLinks = followedLinks.mapNotNull { it.toModel() }.distinctBy { it.key },
    settledFollowedKeys = settledFollowedKeys,
    songOpens = SongOpens(count = songOpenCount.coerceAtLeast(0), dayCount = songOpenDayCount.coerceAtLeast(0), lastEpochDay = lastSongOpenEpochDay),
    isSpreadTheWordShown = isSpreadTheWordShown,
    isChristmasCardDismissed = isChristmasCardDismissed,
    isMetronomePlayed = isMetronomePlayed,
    isBackingPlayed = isBackingPlayed,
    isSongBackingPlayed = isSongBackingPlayed,
    isBackingOfferDismissed = isBackingOfferDismissed,
    updateCheck = UpdateCheck(
        lastEpochDay = lastUpdateCheckEpochDay,
        latestVersion = latestUpdateVersion?.takeIf { it.isNotBlank() },
        latestMinimumOs = latestUpdateMinimumOs?.takeIf { it.isNotBlank() },
        dismissedVersion = dismissedUpdateVersion?.takeIf { it.isNotBlank() },
        dismissedAtEpochMillis = updateDismissedAtEpochMillis,
    ),
    isImportUnfinished = isImportUnfinished,
    preferenceSync = preferenceSync.toModel(),
)

internal fun UserPreferences.toDocument() = UserPreferencesDocument(
    isPerformanceModeEnabled = isPerformanceModeEnabled,
    shouldShowArchivedSetlists = shouldShowArchivedSetlists,
    isLyricsOnlyModeEnabled = !areChordsEnabled,
    areChordsShownInline = areChordsShownInline,
    areSongsEnabled = areSongsEnabled,
    isRandomPicksEnabled = isRandomPicksEnabled,
    isRandomPicksQuestionAnswered = isRandomPicksQuestionAnswered,
    randomPicksSeed = randomPicksSeed?.value,
    randomPicksDrawnAtMillis = randomPicksSeed?.drawnAtMillis ?: 0,
    areSetlistsEnabled = areSetlistsEnabled,
    isMetronomeEnabled = isMetronomeEnabled,
    isTunerEnabled = isTunerEnabled,
    fontScale = fontScale,
    lineSpacing = lineSpacing,
    chordDistance = chordDistance,
    sortingMode = sortingMode.id,
    setlistSortingMode = setlistSortingMode.id,
    uiMode = uiMode.id,
    themeColor = themeColor.id,
    accentColor = accentColor?.id,
    backgroundWarmth = backgroundWarmth,
    isAppIconThemed = isAppIconThemed,
    areTooltipsEnabled = areTooltipsEnabled,
    isCoverArtEnabled = isCoverArtEnabled,
    isSongDetailsLookupEnabled = isSongDetailsLookupEnabled,
    isPictureLinkDownloadEnabled = isPictureLinkDownloadEnabled,
    isPageLinkLoadingEnabled = isPageLinkLoadingEnabled,
    isUpdateCheckEnabled = isUpdateCheckEnabled,
    isAttachmentsEnabled = isAttachmentsEnabled,
    areDrawingsEnabled = areDrawingsEnabled,
    isAudienceScreenEnabled = isAudienceScreenEnabled,
    isAudienceScreenLight = audienceSettings.isLight,
    areAudienceChordsShown = audienceSettings.areChordsShown,
    areAudienceSectionNamesShown = audienceSettings.areSectionNamesShown,
    areAudienceWordlessSectionsShown = audienceSettings.areWordlessSectionsShown,
    isAudienceTitleShown = audienceSettings.isTitleShown,
    isAudiencePlayedSectionHighlighted = audienceSettings.isPlayedSectionHighlighted,
    shouldNumberSections = shouldNumberSections,
    areFoldButtonsShown = areFoldButtonsShown,
    areChordChangeLinesShown = areChordChangeLinesShown,
    areChordBackgroundsShown = areChordBackgroundsShown,
    areLyricsBold = areLyricsBold,
    songLayout = songLayout.id,
    pageTurn = pageTurn.id,
    shouldConfirmNextSong = shouldConfirmNextSong,
    shouldAutoScrollThroughSetlist = shouldAutoScrollThroughSetlist,
    isAutoScrollLeadInEnabled = isAutoScrollLeadInEnabled,
    language = language.id,
    accidentals = chordSpelling.accidentals.id,
    notation = chordSpelling.notation.id,
    areChordDiagramsEnabled = areChordDiagramsEnabled,
    areChordDegreesEnabled = areChordDegreesEnabled,
    chordNames = chordNames.id,
    isChordNamesChosen = isChordNamesChosen,
    capoKeepsKey = capoKeepsKey,
    isChordLibraryEnabled = isChordLibraryEnabled,
    areScalesEnabled = areScalesEnabled,
    areScaleSuggestionsEnabled = areScaleSuggestionsEnabled,
    isDockMetronomeEnabled = isDockMetronomeEnabled,
    isDockTunerEnabled = isDockTunerEnabled,
    areBackingTracksEnabled = areBackingTracksEnabled,
    backingMixer = backingMixer.channels.mapValues { (_, channel) -> BackingChannelDocument(volume = channel.volume, isMuted = channel.isMuted) },
    backingCountInBars = backingCountInBars,
    isEditorVisualShown = isEditorVisualShown,
    instrument = instrument.id,
    tunings = tunings,
    toolCapo = toolCapo,
    areScaleNoteNamesShown = areScaleNoteNamesShown,
    chordVoicings = chordVoicings,
    transpositions = transpositions,
    tempos = tempos,
    capos = capos,
    autoScrollSpeeds = autoScrollSpeeds,
    beatLevels = beatLevels,
    foldedSections = foldedSections.mapValues { (_, keys) -> keys.toList() },
    midiDevices = midiDevices.mapValues { (_, device) -> device.toDocument() },
    midiOutputs = midiOutputs.mapValues { (_, output) -> output.toDocument() },
    midiNumbers = midiNumbers,
    tagMatchMode = tagMatchMode.id,
    languageMatchMode = languageMatchMode.id,
    tagSortingMode = tagSortingMode.id,
    languageSortingMode = languageSortingMode.id,
    tagColors = tagColors,
    printSettings = printSettings.toDocument(),
    metronomeSettings = metronomeSettings.toDocument(),
    tunerSettings = tunerSettings.toDocument(),
    seenWhatsNewVersions = seenWhatsNewVersions,
    isOnboardingPending = isOnboardingPending,
    demoLibraryContentHashes = demoLibraryContentHashes,
    sharedLinkImports = sharedLinkImports,
    followedLinks = followedLinks.map { it.toDocument() },
    settledFollowedKeys = settledFollowedKeys,
    songOpenCount = songOpens.count,
    songOpenDayCount = songOpens.dayCount,
    lastSongOpenEpochDay = songOpens.lastEpochDay,
    isSpreadTheWordShown = isSpreadTheWordShown,
    isChristmasCardDismissed = isChristmasCardDismissed,
    isMetronomePlayed = isMetronomePlayed,
    isBackingPlayed = isBackingPlayed,
    isSongBackingPlayed = isSongBackingPlayed,
    isBackingOfferDismissed = isBackingOfferDismissed,
    lastUpdateCheckEpochDay = updateCheck.lastEpochDay,
    latestUpdateVersion = updateCheck.latestVersion,
    latestUpdateMinimumOs = updateCheck.latestMinimumOs,
    dismissedUpdateVersion = updateCheck.dismissedVersion,
    updateDismissedAtEpochMillis = updateCheck.dismissedAtEpochMillis,
    isImportUnfinished = isImportUnfinished,
    preferenceSync = preferenceSync.toDocument(),
)

internal fun PrintSettingsDocument.toModel() = PrintSettings(
    format = PrintSettings.Format.entries.firstOrNull { it.id == format } ?: PrintSettings.Format.PDF,
    paper = PrintSettings.Paper.entries.firstOrNull { it.id == paper } ?: PrintSettings.Paper.A4,
    isLandscape = isLandscape,
    fontSize = fontSize,
    lineSpacing = lineSpacing,
    chordDistance = chordDistance,
    marginMm = marginMm,
    columns = columns,
    showChords = showChords,
    showChordsInline = showChordsInline,
    showChordBackgrounds = showChordBackgrounds,
    showChordChangeLines = showChordChangeLines,
    showTabs = showTabs ?: showChords,
    showSheetMusic = showSheetMusic ?: showChords,
    showChordDiagrams = showChordDiagrams,
    showChordDegrees = showChordDegrees,
    showScales = showScales,
    showKey = showKey ?: showMetadata,
    showTempo = showTempo ?: showMetadata,
    showSectionNumbers = showSectionNumbers,
    showLyricsBold = showLyricsBold,
    showComments = showComments,
    showDrawings = showDrawings,
    showTitle = showTitle,
    showMetadata = showMetadata,
    showPageNumbers = showPageNumbers,
    startSongsOnNewPage = startSongsOnNewPage,
    includeSetlistOverview = includeSetlistOverview,
    includeSongSheets = includeSongSheets,
    overviewColumns = overviewColumns,
    showOverviewDetails = showOverviewDetails ?: showMetadata,
    exportsAsPlayed = exportsAsPlayed,
).normalized()

internal fun PrintSettings.toDocument() = normalized().let { settings ->
    PrintSettingsDocument(
        format = settings.format.id,
        paper = settings.paper.id,
        isLandscape = settings.isLandscape,
        fontSize = settings.fontSize,
        lineSpacing = settings.lineSpacing,
        chordDistance = settings.chordDistance,
        marginMm = settings.marginMm,
        columns = settings.columns,
        showChords = settings.showChords,
        showChordsInline = settings.showChordsInline,
        showChordBackgrounds = settings.showChordBackgrounds,
        showChordChangeLines = settings.showChordChangeLines,
        showTabs = settings.showTabs,
        showSheetMusic = settings.showSheetMusic,
        showChordDiagrams = settings.showChordDiagrams,
        showChordDegrees = settings.showChordDegrees,
        showScales = settings.showScales,
        showKey = settings.showKey,
        showTempo = settings.showTempo,
        showSectionNumbers = settings.showSectionNumbers,
        showLyricsBold = settings.showLyricsBold,
        showComments = settings.showComments,
        showDrawings = settings.showDrawings,
        showTitle = settings.showTitle,
        showMetadata = settings.showMetadata,
        showPageNumbers = settings.showPageNumbers,
        startSongsOnNewPage = settings.startSongsOnNewPage,
        includeSetlistOverview = settings.includeSetlistOverview,
        includeSongSheets = settings.includeSongSheets,
        overviewColumns = settings.overviewColumns,
        showOverviewDetails = settings.showOverviewDetails,
        exportsAsPlayed = settings.exportsAsPlayed,
    )
}

internal fun MetronomeSettingsDocument.toModel() = MetronomeSettings(
    soundId = sound,
    volume = volume.takeIf { it.isFinite() }?.toVolumeStep() ?: 1f,
    subdivisionId = subdivision,
    isVisualBeatEnabled = isVisualBeatEnabled,
    isHapticBeatEnabled = isHapticBeatEnabled,
    beatLevels = beatLevels,
    bpm = bpm.coerceIn(MetronomeSettings.TEMPO_RANGE),
    timeSignature = timeSignature,
    isChangeOnNextBar = isChangeOnNextBar,
)

private fun BackingChannelDocument.toModel() = BackingChannel(volume = volume.takeIf { it.isFinite() }?.toVolumeStep() ?: 1f, isMuted = isMuted)

/**
 * The nearest step of a volume stored by a version whose slider had none. Only silence itself reads as silence: a volume
 * under half a step is the first step, since rounding it to zero would mute a click that was heard.
 */
private fun Float.toVolumeStep(): Float {
    val step = (coerceIn(0f, 1f) * MetronomeSettings.VOLUME_STEPS).roundToInt()
    return (if (this > 0f) step.coerceAtLeast(1) else step) / MetronomeSettings.VOLUME_STEPS.toFloat()
}

internal fun MetronomeSettings.toDocument() = MetronomeSettingsDocument(
    sound = soundId,
    volume = volume,
    subdivision = subdivisionId,
    isVisualBeatEnabled = isVisualBeatEnabled,
    isHapticBeatEnabled = isHapticBeatEnabled,
    beatLevels = beatLevels,
    bpm = bpm,
    timeSignature = timeSignature,
    isChangeOnNextBar = isChangeOnNextBar,
)

/** Whether this document was written before the tuner and the chord diagrams shared one instrument: it names none. */
private val UserPreferencesDocument.predatesInstrument get() = instrument.isBlank()

/**
 * The instrument in the player's hands. A document written before the tuner and the chord diagrams shared one instrument
 * has none, and it is derived from the two old answers: the tuner's first, since it is the more specific one (a
 * seven-string player told the tuner so and the diagrams Other), otherwise the diagrams' instrument. An instrument this
 * version does not know is the guitar, with every tuning of the document kept.
 */
private fun UserPreferencesDocument.instrument() = if (predatesInstrument) {
    UserPreferences.Instrument.ofTuningId(tunerSettings.instrument)
        ?: UserPreferences.Instrument.fromId(chordInstrument)
        ?: UserPreferences.Instrument.GUITAR
} else {
    UserPreferences.Instrument.fromId(instrument) ?: UserPreferences.Instrument.GUITAR
}

/** The tunings picked for each instrument; on a document from before [instrument] the diagrams', plus the tuner's own. */
private fun UserPreferencesDocument.tunings(): Map<String, String> {
    if (!predatesInstrument) return tunings
    val tunerTuning = tunerSettings.instrument
    val tunerInstrument = UserPreferences.Instrument.ofTuningId(tunerTuning)
    return if (tunerInstrument == null || tunerTuning == tunerInstrument.id) chordTunings else chordTunings + (tunerInstrument.id to tunerTuning)
}

internal fun TunerSettingsDocument.toModel() = TunerSettings(
    mode = TunerSettings.Mode.entries.firstOrNull { it.id == mode } ?: TunerSettings.Mode.STRINGS,
    referencePitch = referencePitch.coerceIn(TunerSettings.REFERENCE_PITCH_RANGE),
    hasTurnedOnMicrophone = hasTurnedOnMicrophone,
)

internal fun TunerSettings.toDocument() = TunerSettingsDocument(
    mode = mode.id,
    referencePitch = referencePitch,
    hasTurnedOnMicrophone = hasTurnedOnMicrophone,
)
