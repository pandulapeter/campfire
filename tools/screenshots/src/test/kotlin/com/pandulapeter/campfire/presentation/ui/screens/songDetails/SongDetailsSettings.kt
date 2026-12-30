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

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.ChordNames
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.PageTurn
import com.pandulapeter.campfire.data.model.preferences.SongLayout
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Accidentals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Notation
import com.pandulapeter.campfire.screenshots.Setting
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.combination
import com.pandulapeter.campfire.screenshots.combinedWindows
import com.pandulapeter.campfire.screenshots.on
import com.pandulapeter.campfire.screenshots.preference
import com.pandulapeter.campfire.screenshots.setting
import com.pandulapeter.campfire.screenshots.switch

/** Song details as one combination of [songDetailsSettings] shows it. */
internal data class SongScreen(
    val preferences: UserPreferences,
    val song: CombinedSong = CombinedSong.CHORDS_AND_TABS,
    val window: TestWindow = TestWindow.PHONE,
    val textScale: Float = 1f,
    val source: SongSource = SongSource.LIBRARY,
    val overrides: CombinedOverrides = CombinedOverrides.NONE,
)

/**
 * The songs the combinations are read with, each of a kind the screen treats apart: with something to transpose
 * ([canTranspose]: chords, or a tune), with a tab or styles that play a backing
 * ([hasBacking]), or with details of its own for its sheet, which read only mode offers for no other ([hasInfo]).
 */
internal enum class CombinedSong(val title: String, val fileName: String, val canTranspose: Boolean = true, val hasBacking: Boolean = false, val hasInfo: Boolean = false) {
    CHORDS_AND_TABS("The Long Road North", "campfire_tests-the_long_road_north.cho", hasBacking = true),
    TUNE("A Tune", "campfire_tests-a_tune.cho"),
    LYRICS_ONLY("Spoken Word Around the Fire", "campfire_tests-spoken_word_around_the_fire.cho", canTranspose = false),
    RIGHT_TO_LEFT("Shir Aroch", "campfire_tests-shir_aroch.cho"),
    OWN_BACKING("A Song with a Backing", "campfire_tests-a_song_with_a_backing.cho", hasBacking = true),
    VERY_LONG("A Very Long Song", "campfire_tests-a_very_long_song.cho", hasInfo = true),
    PICTURE("A Song with a Picture", "campfire_tests-a_song_with_a_picture.cho", hasInfo = true),
}

/**
 * Where the song is opened from, which decides whose overrides it is played with, and whether the app has setlists
 * ([areSetlistsEnabled]): one setting, since a song read from a setlist leaves the screen with them.
 */
internal enum class SongSource(val areSetlistsEnabled: Boolean = true) {
    LIBRARY,
    LIBRARY_ALONE(areSetlistsEnabled = false),
    SETLIST,
    ARCHIVED_SETLIST,
}

/** How the song is played apart from what its file says. */
internal enum class CombinedOverrides(val transposition: Int, val capo: Int?, val tempo: Int?) {
    NONE(transposition = 0, capo = null, tempo = null),
    TRANSPOSED(transposition = 3, capo = null, tempo = 90),
    CAPOED(transposition = -2, capo = 4, tempo = null),
}

/** Everything that changes what song details shows or lets be reached, with the values worth telling apart. */
internal val songDetailsSettings: List<Setting<SongScreen>> get() = surroundings + songPreferences.map { setting ->
    setting.on<SongScreen>({ it.preferences }) { copy(preferences = it) }
}

/**
 * Where three settings and more decide one thing together, which pairs alone may never bring about at once: what the
 * dock is left with, an override shown and free to be undone, and the directions a page reads in.
 */
internal fun songDetailsCombinations(): List<Map<Int, Int>> = with(songDetailsSettings) {
    val editable = "isPerformanceModeEnabled" to "false"
    val chords = "areChordsEnabled" to "true"
    val noChords = "areChordsEnabled" to "false"
    val metronome = arrayOf("isMetronomeEnabled" to "true", "isDockMetronomeEnabled" to "true")
    val tuner = arrayOf("isTunerEnabled" to "true", "isDockTunerEnabled" to "true")
    val scales = arrayOf("areScalesEnabled" to "true", "areScaleSuggestionsEnabled" to "true")
    val playing = arrayOf("song" to "CHORDS_AND_TABS", editable, chords, *metronome)
    listOf(
        combination("overrides" to "TRANSPOSED", "opened from" to "LIBRARY", "window" to "phone", *playing),
        combination("overrides" to "CAPOED", "opened from" to "SETLIST", "instrument" to "GUITAR", "window" to "desktop", *playing),
        combination("overrides" to "CAPOED", "instrument" to "KEYBOARD", "chordNames" to "SOUNDING", "opened from" to "LIBRARY", *playing),
        combination("song" to "TUNE", "overrides" to "TRANSPOSED", "opened from" to "LIBRARY", editable, chords),
        combination("song" to "TUNE", "overrides" to "CAPOED", "opened from" to "SETLIST", editable, chords, "window" to "phone"),
        combination("areChordDiagramsEnabled" to "false", chords, *tuner, *metronome, "window" to "phone"),
        combination("areChordDiagramsEnabled" to "true", "instrument" to "VIOLIN", chords, *tuner, "text scale" to "2.0"),
        combination("song" to "CHORDS_AND_TABS", noChords, *scales, *metronome, "opened from" to "SETLIST", "window" to "phone"),
        combination("song" to "OWN_BACKING", noChords, "areScaleSuggestionsEnabled" to "false", "areBackingTracksEnabled" to "true", *metronome, "window" to "phone"),
        combination("song" to "OWN_BACKING", chords, "areBackingTracksEnabled" to "true", "reading" to "(CONTINUOUS, PAGE)", *metronome, "window" to "phone on its side"),
        combination("song" to "RIGHT_TO_LEFT", "language" to "ENGLISH", "reading" to "(PAGES, COLUMN)", "opened from" to "SETLIST", "window" to "tablet"),
        combination("song" to "VERY_LONG", "reading" to "(PAGES, PAGE)", "fontScale" to "2.5", "text scale" to "2.0", "window" to "phone"),
    ) + dockCombinations()
}

/**
 * Every combination of the switches that decide what the dock holds, all of its controls off at once included, with the
 * features behind them on: what one of them takes from the dock has to be within reach elsewhere whatever the others say.
 */
private fun dockCombinations(): List<Map<Int, Int>> = with(songDetailsSettings) {
    val switches = listOf("areChordsEnabled", "areChordDiagramsEnabled", "areScaleSuggestionsEnabled", "isDockMetronomeEnabled", "isDockTunerEnabled")
    val features = arrayOf("song" to "CHORDS_AND_TABS", "areScalesEnabled" to "true", "isMetronomeEnabled" to "true", "isTunerEnabled" to "true")
    val windows = combinedWindows.keys.toList()
    List(1 shl switches.size) { index ->
        val values = switches.mapIndexed { bit, name -> name to (index shr bit and 1 == 1).toString() }
        // The windows in turn, shifted with every four, so that no switch is ever tied to the window it is shown in.
        combination(*features, *values.toTypedArray(), "window" to windows[(index + index / windows.size + index / (windows.size * windows.size)) % windows.size])
    }
}

/** What song details depends on besides the preferences. */
private val surroundings: List<Setting<SongScreen>> = listOf(
    setting("song", CombinedSong.entries) { copy(song = it) },
    setting("window", combinedWindows.keys.toList()) { copy(window = combinedWindows.getValue(it)) },
    setting("text scale", listOf(1f, 2f)) { copy(textScale = it) },
    setting("overrides", CombinedOverrides.entries, setOf(UserPreferences::transpositions.name, UserPreferences::capos.name, UserPreferences::tempos.name)) {
        copy(overrides = it)
    },
    setting("opened from", SongSource.entries, setOf(UserPreferences::areSetlistsEnabled.name)) { copy(source = it) },
)

/** The preferences song details reads, less the ones `unvariedPreferences` gives a reason for. */
private val songPreferences: List<Setting<UserPreferences>> = listOf(
    preference(UserPreferences::language, AppLanguage.ENGLISH, AppLanguage.HEBREW, AppLanguage.GERMAN) { copy(language = it) },
    setting(
        name = "reading",
        values = listOf(
            SongLayout.PAGES to PageTurn.PAGE,
            SongLayout.PAGES to PageTurn.COLUMN,
            SongLayout.CONTINUOUS to PageTurn.PAGE,
            SongLayout.AUTOMATIC to PageTurn.COLUMN,
        ),
        preferences = setOf(UserPreferences::songLayout.name, UserPreferences::pageTurn.name),
    ) { (layout, turn) -> copy(songLayout = layout, pageTurn = turn) },
    preference(UserPreferences::instrument, Instrument.GUITAR, Instrument.KEYBOARD, Instrument.VIOLIN, Instrument.UKULELE) { copy(instrument = it) },
    preference(UserPreferences::fontScale, UserPreferences.DEFAULT_FONT_SCALE, UserPreferences.MIN_FONT_SCALE, UserPreferences.MAX_FONT_SCALE) { copy(fontScale = it) },
    preference(UserPreferences::lineSpacing, 0, LineSpacing.MIN, LineSpacing.MAX) { copy(lineSpacing = it) },
    preference(UserPreferences::chordDistance, ChordDistance.MIN, ChordDistance.MAX) { copy(chordDistance = it) },
    setting("chordSpelling", listOf(Notation.STANDARD, Notation.LATIN, Notation.ROMAN), setOf(UserPreferences::chordSpelling.name)) {
        copy(chordSpelling = UserPreferences.ChordSpelling(if (it == Notation.LATIN) Accidentals.FLATS else Accidentals.ORIGINAL, it))
    },
    preference(UserPreferences::chordNames, ChordNames.SHAPES, ChordNames.SOUNDING) { copy(chordNames = it) },
    switch(UserPreferences::capoKeepsKey) { copy(capoKeepsKey = it) },
    switch(UserPreferences::isPerformanceModeEnabled) { copy(isPerformanceModeEnabled = it) },
    switch(UserPreferences::areChordsEnabled) { copy(areChordsEnabled = it) },
    switch(UserPreferences::areChordDiagramsEnabled) { copy(areChordDiagramsEnabled = it) },
    switch(UserPreferences::areChordDegreesEnabled) { copy(areChordDegreesEnabled = it) },
    switch(UserPreferences::areChordsShownInline) { copy(areChordsShownInline = it) },
    switch(UserPreferences::areChordChangeLinesShown) { copy(areChordChangeLinesShown = it) },
    switch(UserPreferences::areChordBackgroundsShown) { copy(areChordBackgroundsShown = it) },
    switch(UserPreferences::areScalesEnabled) { copy(areScalesEnabled = it) },
    switch(UserPreferences::areScaleSuggestionsEnabled) { copy(areScaleSuggestionsEnabled = it) },
    switch(UserPreferences::isMetronomeEnabled) { copy(isMetronomeEnabled = it) },
    switch(UserPreferences::isDockMetronomeEnabled) { copy(isDockMetronomeEnabled = it) },
    switch(UserPreferences::isTunerEnabled) { copy(isTunerEnabled = it) },
    switch(UserPreferences::isDockTunerEnabled) { copy(isDockTunerEnabled = it) },
    switch(UserPreferences::areBackingTracksEnabled) { copy(areBackingTracksEnabled = it) },
    switch(UserPreferences::shouldConfirmNextSong) { copy(shouldConfirmNextSong = it) },
    switch(UserPreferences::shouldNumberSections) { copy(shouldNumberSections = it) },
    switch(UserPreferences::areFoldButtonsShown) { copy(areFoldButtonsShown = it) },
    switch(UserPreferences::areTitleLinksShown) { copy(areTitleLinksShown = it) },
    switch(UserPreferences::areLyricsBold) { copy(areLyricsBold = it) },
)
