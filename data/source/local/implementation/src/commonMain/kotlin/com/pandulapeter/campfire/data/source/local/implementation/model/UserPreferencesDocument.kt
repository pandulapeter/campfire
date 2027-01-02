/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.model

import com.pandulapeter.campfire.data.model.preferences.BackingCountIn
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import kotlinx.serialization.Serializable

/**
 * The on-disk shape of `preferences.json`. Every field is defaulted, so a document written by an older version keeps
 * loading instead of being discarded; the enums are stored by their stable `id` rather than by ordinal.
 *
 * The song cards' details were once chosen per list, under `isKeyShown`, `isTempoShown`, `isDurationShownOnSongCards`,
 * `isKeyShownOnSetlistCards`, `isTempoShownOnSetlistCards`, `isDurationShownOnSetlistCards`, `tempoOnSongCards`, and
 * `tempoOnSetlistCards`. They are no longer read, and are never given to another field: an older version still reads
 * what it wrote there. Nor is `isSongLayoutChosen`, whether a question about the layout had been answered.
 *
 * A layout or a page turn a document does not name is the one its version drew, pages turned by the page, and not what a
 * new installation starts with ([forNewInstallation]).
 */
@Serializable
internal data class UserPreferencesDocument(
    val isPerformanceModeEnabled: Boolean = false,
    val shouldShowArchivedSetlists: Boolean = false,
    // The inverse of UserPreferences.areChordsEnabled, stored under the name the switch had before, so that a document
    // written either way still says the same thing.
    val isLyricsOnlyModeEnabled: Boolean = false,
    val areChordsShownInline: Boolean = false,
    val areSongsEnabled: Boolean = true,
    val isRandomPicksEnabled: Boolean = true,
    val isRandomPicksQuestionAnswered: Boolean = false,
    val randomPicksSeed: Long? = null,
    val randomPicksDrawnAtMillis: Long = 0,
    val areSetlistsEnabled: Boolean = true,
    val isMetronomeEnabled: Boolean = true,
    val isTunerEnabled: Boolean = true,
    val fontScale: Float = 1f,
    val lineSpacing: Int = 0,
    val chordDistance: Int = 0,
    val sortingMode: String = "",
    val setlistSortingMode: String = "",
    val uiMode: String = "",
    val themeColor: String = "",
    val accentColor: String? = null,
    val backgroundWarmth: Int = 0,
    val isAppIconThemed: Boolean = true,
    val areTooltipsEnabled: Boolean = true,
    val isCoverArtEnabled: Boolean = true,
    val isSongDetailsLookupEnabled: Boolean = true,
    val isPictureLinkDownloadEnabled: Boolean = true,
    val isPageLinkLoadingEnabled: Boolean = true,
    val isUpdateCheckEnabled: Boolean = true,
    val isAttachmentsEnabled: Boolean = true,
    val areDrawingsEnabled: Boolean = true,
    val isAudienceScreenEnabled: Boolean = true,
    val isAudienceScreenLight: Boolean = false,
    val areAudienceChordsShown: Boolean = false,
    val areAudienceSectionNamesShown: Boolean = true,
    val areAudienceWordlessSectionsShown: Boolean = true,
    val isAudienceTitleShown: Boolean = true,
    val isAudiencePlayedSectionHighlighted: Boolean = true,
    val shouldNumberSections: Boolean = true,
    val areFoldButtonsShown: Boolean = true,
    val areChordChangeLinesShown: Boolean = false,
    val areChordBackgroundsShown: Boolean = false,
    val areLyricsBold: Boolean = false,
    val songLayout: String = "",
    val pageTurn: String = "",
    val shouldConfirmNextSong: Boolean = true,
    val shouldAutoScrollThroughSetlist: Boolean = true,
    val isAutoScrollLeadInEnabled: Boolean = true,
    val language: String = "",
    val accidentals: String = "",
    val notation: String = "",
    // What the notation was before there could be more than two: only read, for a document that has no notation yet.
    val isGermanNotationEnabled: Boolean = false,
    val areChordDiagramsEnabled: Boolean = true,
    val areChordDegreesEnabled: Boolean = false,
    val chordNames: String = "",
    val isChordNamesChosen: Boolean = false,
    val capoKeepsKey: Boolean = false,
    val isChordLibraryEnabled: Boolean = true,
    val areScalesEnabled: Boolean = true,
    val areScaleSuggestionsEnabled: Boolean = true,
    val isDockMetronomeEnabled: Boolean = true,
    val isDockTunerEnabled: Boolean = true,
    val areBackingTracksEnabled: Boolean = true,
    val backingMixer: Map<String, BackingChannelDocument> = emptyMap(),
    val backingCountInBars: Int = BackingCountIn.DEFAULT_BARS,
    val isEditorVisualShown: Boolean = true,
    val instrument: String = "",
    val tunings: Map<String, String> = emptyMap(),
    val toolCapo: Int = 0,
    val areScaleNoteNamesShown: Boolean = false,
    // What the chord diagrams were drawn for before the tuner and the diagrams shared one instrument: only read, for a
    // document that has no instrument yet, and never written again.
    val chordInstrument: String = "",
    val chordTunings: Map<String, String> = emptyMap(),
    val chordVoicings: Map<String, Map<String, String>> = emptyMap(),
    val transpositions: Map<String, Int> = emptyMap(),
    val tempos: Map<String, Int> = emptyMap(),
    val capos: Map<String, Int> = emptyMap(),
    val autoScrollSpeeds: Map<String, Int> = emptyMap(),
    val beatLevels: Map<String, Map<String, List<String>>> = emptyMap(),
    val foldedSections: Map<String, List<String>> = emptyMap(),
    val midiDevices: Map<String, MidiDeviceDocument> = emptyMap(),
    val midiOutputs: Map<String, MidiDeviceOutputDocument> = emptyMap(),
    val midiNumbers: Map<String, Map<String, List<Int?>>> = emptyMap(),
    val tagMatchMode: String = "",
    val languageMatchMode: String = "",
    val tagSortingMode: String = "",
    val languageSortingMode: String = "",
    val tagColors: Map<String, String> = emptyMap(),
    val printSettings: PrintSettingsDocument = PrintSettingsDocument(),
    val metronomeSettings: MetronomeSettingsDocument = MetronomeSettingsDocument(),
    val tunerSettings: TunerSettingsDocument = TunerSettingsDocument(),
    val seenWhatsNewVersions: Set<String> = emptySet(),
    val isOnboardingPending: Boolean = false,
    val demoLibraryContentHashes: Map<String, String> = emptyMap(),
    val sharedLinkImports: Map<String, List<String>> = emptyMap(),
    val followedLinks: List<FollowedLinkDocument> = emptyList(),
    val settledFollowedKeys: Set<String> = emptySet(),
    val songOpenCount: Int = 0,
    val songOpenDayCount: Int = 0,
    val lastSongOpenEpochDay: Long? = null,
    val isSpreadTheWordShown: Boolean = false,
    val isChristmasCardDismissed: Boolean = false,
    val isMetronomePlayed: Boolean = false,
    val isBackingPlayed: Boolean = false,
    val isSongBackingPlayed: Boolean = false,
    val isBackingOfferDismissed: Boolean = false,
    val lastUpdateCheckEpochDay: Long? = null,
    val latestUpdateVersion: String? = null,
    val latestUpdateMinimumOs: String? = null,
    val dismissedUpdateVersion: String? = null,
    val updateDismissedAtEpochMillis: Long? = null,
    val isImportUnfinished: Boolean = false,
    val preferenceSync: PreferenceSyncDocument = PreferenceSyncDocument(),
) {

    companion object {

        /** What an installation with no document yet starts with. */
        fun forNewInstallation() = UserPreferencesDocument(
            songLayout = SongLayout.AUTOMATIC.id,
            pageTurn = PageTurn.COLUMN.id,
            isOnboardingPending = true,
        )
    }
}

/** The categories by id, the ones this version does not know dropped; [categories] null until any was picked. */
@Serializable
internal data class PreferenceSyncDocument(
    val isEnabled: Boolean = false,
    val categories: List<String>? = null,
    val joined: List<String> = emptyList(),
    val undecided: List<String> = emptyList(),
    val answer: String? = null,
)

@Serializable
internal data class PrintSettingsDocument(
    val format: String = "link",
    val paper: String = "a4",
    val isLandscape: Boolean = false,
    val fontSize: Int = 12,
    val lineSpacing: Int = 0,
    val chordDistance: Int = 0,
    val marginMm: Int = 15,
    val columns: Int = 1,
    val showChords: Boolean = true,
    val showChordsInline: Boolean = false,
    val showChordBackgrounds: Boolean = false,
    val showChordChangeLines: Boolean = false,
    /** Null in a document from before the tablature had a box of its own, when [showChords] printed it, so that its choice still holds. */
    val showTabs: Boolean? = null,
    /**
     * Null in a document from before sheet music had a box of its own, when [showChords] printed it, so that its choice
     * still holds. Since a field equal to its default is not written, a document from the version that added the box
     * with the box ticked reads the same way; those are few, the box is one tick away, and from the next save the key
     * is always written.
     */
    val showSheetMusic: Boolean? = null,
    val showChordDiagrams: Boolean = true,
    val showChordDegrees: Boolean = false,
    val showScales: Boolean = true,
    /**
     * Null in a document from before the key and the tempo had boxes of their own, when [showMetadata] printed them, so
     * that somebody who had unticked that box does not find them printed again.
     */
    val showKey: Boolean? = null,
    /** As [showKey]. */
    val showTempo: Boolean? = null,
    val showSectionNumbers: Boolean = true,
    val showLyricsBold: Boolean = false,
    val showComments: Boolean = true,
    val showDrawings: Boolean = true,
    val showTitle: Boolean = true,
    val showMetadata: Boolean = true,
    val showPageNumbers: Boolean = true,
    val startSongsOnNewPage: Boolean = true,
    val includeSetlistOverview: Boolean = true,
    val includeSongSheets: Boolean = true,
    val overviewColumns: Int = 1,
    /** Null in a document written before the running order had a switch of its own, which [showMetadata] then stands for. */
    val showOverviewDetails: Boolean? = null,
    val exportsAsPlayed: Boolean = true,
)

/**
 * One kind of instrument of the backing's mix, by the kind's id in [UserPreferencesDocument.backingMixer]. The default
 * [volume] is what a channel stored without one means, since defaults are not written: never changed to a kind's own
 * default, which is only for a kind with no channel, or every kind stored at full volume would change its level.
 */
@Serializable
internal data class BackingChannelDocument(
    val volume: Float = 1f,
    val isMuted: Boolean = false,
)

/**
 * The ids are the metronome's own and are checked where they are read into its types, in `:presentation`.
 *
 * Whether song details opened with the metronome panel in its app bar was once kept under `isSongPanelShown`. The panel
 * is gone, so the key is no longer read or written; an older version still reads what it wrote there.
 */
@Serializable
internal data class MetronomeSettingsDocument(
    val sound: String = "click",
    val volume: Float = 1f,
    val subdivision: String = "none",
    val isVisualBeatEnabled: Boolean = true,
    val isHapticBeatEnabled: Boolean = true,
    val beatLevels: Map<String, List<String>> = emptyMap(),
    val bpm: Int = 120,
    val timeSignature: String = "4/4",
    val isChangeOnNextBar: Boolean = true,
)

/**
 * [instrument] is what the tuner listened for before it shared the instrument with the chord diagrams, its own tuning
 * id or `chromatic`: only read, for a document that has no instrument of its own, and never written again (`chromatic`
 * names no instrument, so the diagrams' is taken). Its default is blank rather than the `chromatic` it once was, since
 * that default was never written: a document without the key is a tuner nobody set, which opens on the instrument like
 * a fresh installation's.
 *
 * [mode] is not named `isChromatic`, the key of a Chromatic switch that an older version wrote and a later one dropped:
 * what that one still says was left behind by a player who has tuned to their strings since.
 */
@Serializable
internal data class TunerSettingsDocument(
    val instrument: String = "",
    val mode: String = "strings",
    val referencePitch: Int = 440,
    val hasTurnedOnMicrophone: Boolean = false,
)
