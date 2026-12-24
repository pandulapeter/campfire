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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered
import com.pandulapeter.campfire.presentation.ui.navigation.FeatureSwitches

// Which rows of the Preferences are there at all. A row that changes nothing in the current state, because a Feature is
// off or another preference takes what it adds, is hidden, fading and folding (`AnimatedSettingsRow`), never disabled;
// what it is set to is kept, for when it matters again.

/** Whether the Dock section's Metronome switch is there: only with the Metronome feature on. */
internal fun isDockMetronomeSwitchShown(userPreferences: UserPreferences?) = FeatureSwitches.of(userPreferences).isMetronomeEnabled

/**
 * Whether the Dock section's Tuner switch is there: only with the Tuner feature on and the chords shown. It needs the
 * dock's instrument card to put the tuner in, which song details has wherever the chords are shown (one line with the
 * diagrams off); without the chords the song's menu holds the tuner whatever the switch says (`songDetailsToolsOf`).
 */
internal fun isDockTunerSwitchShown(userPreferences: UserPreferences?) =
    FeatureSwitches.of(userPreferences).isTunerEnabled && userPreferences?.areChordsEnabled != false

/**
 * Whether the Dock section's Scale suggestions switch is there: only with the Scales feature on, whose sheet they open,
 * and a chord to read them off, a song's shown or the Chords tab's, whose chord sheets end in the scales for their chord
 * by this switch too.
 */
internal fun isScaleSuggestionsSwitchShown(userPreferences: UserPreferences?) = FeatureSwitches.of(userPreferences).let {
    it.areScalesEnabled && (userPreferences?.areChordsEnabled != false || it.isChordLibraryEnabled)
}

/** Whether Show chords inline, Background behind chords, and Chord diagrams are there: only with the chords shown, which they draw. */
internal fun areChordRowsShown(userPreferences: UserPreferences?) = userPreferences?.areChordsEnabled != false

/** Whether Chord distance and Chord change lines are there: only with the chords shown over the words, as one written among them has no distance and already stands where it changes. */
internal fun areRowsOfChordsOverWordsShown(userPreferences: UserPreferences?) =
    areChordRowsShown(userPreferences) && userPreferences?.areChordsShownInline != true

/**
 * Whether the Song page's Dock section is there: while any of its rows is (the diagrams' with the chords, the
 * Metronome's with its feature, the scale suggestions' with a chord sheet to end in them). With none left the section goes
 * with its heading.
 */
internal fun isDockSectionShown(userPreferences: UserPreferences?) = userPreferences?.areChordsEnabled != false ||
    FeatureSwitches.of(userPreferences).isMetronomeEnabled || isScaleSuggestionsSwitchShown(userPreferences)

/**
 * Whether the Chord degrees switch is there: wherever a diagram it labels is drawn, a song's (the Songs feature with its
 * chords and diagrams shown, in no numbering, which already names a song's chords by their degrees) or a scale sheet's
 * chords (the Chords and the Scales features both), which keep their letters and their numerals.
 */
internal fun isChordDegreesSwitchShown(userPreferences: UserPreferences?): Boolean {
    val features = FeatureSwitches.of(userPreferences)
    val isSongDiagramLabelled = features.areSongsEnabled && userPreferences?.areChordsEnabled != false &&
        userPreferences?.areChordDiagramsEnabled != false && userPreferences?.chordSpelling?.notation?.isNumbering != true
    return isSongDiagramLabelled || (features.isChordLibraryEnabled && features.areScalesEnabled)
}

/**
 * Whether the notation and the accidentals are there: wherever anything shown names a chord or a key, a song's chords
 * (the Songs feature with the chords shown), the Chords tab, or the Scales tab. With none of them the whole Names section
 * goes, its heading too.
 */
internal fun areChordSpellingRowsShown(userPreferences: UserPreferences?) = FeatureSwitches.of(userPreferences).let {
    (it.areSongsEnabled && userPreferences?.areChordsEnabled != false) || it.isChordLibraryEnabled || it.areScalesEnabled
}

/**
 * Whether the Song page's Setlists section is there (Confirm the next song, Keep scrolling through the setlist): only with
 * the Setlists feature on, as only a setlist pages on to a next song. With it off the section goes with its heading.
 */
internal fun isSetlistsSectionShown(userPreferences: UserPreferences?) = FeatureSwitches.of(userPreferences).areSetlistsEnabled

/**
 * Whether the rows about a song's capo (Chord names with a capo, Capo keeps the key) are there: only with the songs and
 * their chords shown. Capo keeps the key moves what the band hears, so it stays on the keyboard too, whose capo stepper is
 * the band's.
 */
internal fun areSongCapoRowsShown(userPreferences: UserPreferences?) =
    FeatureSwitches.of(userPreferences).areSongsEnabled && userPreferences?.areChordsEnabled != false

/**
 * Whether Chord names with a capo is there: as [areSongCapoRowsShown], but never on the keyboard, which is fingered as it
 * sounds and always reads what sounds, as the row's description says.
 */
internal fun isChordNamesRowShown(userPreferences: UserPreferences?) =
    areSongCapoRowsShown(userPreferences) && userPreferences?.instrument != UserPreferences.Instrument.KEYBOARD

/**
 * Whether the Song page's Audience screen section is there: only with its feature on, and where an audience screen can be
 * shown at all ([isAudienceScreenSupported]), which not every platform can.
 */
internal fun isAudienceSectionShown(userPreferences: UserPreferences?, isAudienceScreenSupported: Boolean) =
    isAudienceScreenSupported && userPreferences.isAudienceScreenOffered

/** Whether the Audience screen section's Sections with nothing to sing is there: only with the sections named, as such a section is nothing but its name. */
internal fun isAudienceWordlessSectionsRowShown(userPreferences: UserPreferences?) = userPreferences?.audienceSettings?.areSectionNamesShown != false

/** Whether the Audience screen section's Highlight what is played is there: only with the Backing tracks feature on, which play it. */
internal fun isAudiencePlayedSectionRowShown(userPreferences: UserPreferences?) = FeatureSwitches.of(userPreferences).areBackingTracksEnabled
