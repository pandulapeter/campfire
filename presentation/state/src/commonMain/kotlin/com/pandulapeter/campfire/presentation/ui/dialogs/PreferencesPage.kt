/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.audience.isAudienceScreenOffered

/**
 * One page of the Preferences, grouped by what it is about rather than by the screen it changes, so that one page serves
 * every screen it affects. The order is the same in the sheet's buttons and in Settings' categories.
 */
enum class PreferencesPage {
    GENERAL,
    SONG,
    CHORDS,
    METRONOME,
    BACKING,
    AUDIENCE,
}

/**
 * Where the Preferences sheet is opened from, which decides the pages it has: only those that change something on that
 * screen, a page that would change nothing there being left out rather than disabled (Settings has a category for every
 * one). General changes every screen, so it is always there. Song details plays a song's backing from its grids, so it
 * has the Backing page, its count-in and mix, in read only mode too.
 * The song editor has the Song page, whose line spacing and chord change lines its Visual pane draws by, but never the
 * Chords page: its field is typed in the reader's notation and read back in it at Save, so the notation is held
 * while an editor is open (see `EditorNotation`), and a choice made there would seem to do nothing.
 * The song and setlist lists, whose sheet only their read only mark opens, have the Chords page for the keys on their rows.
 * The Metronome tab opens no sheet, the Metronome page being on the tab itself; the Backing screen sounds the click too,
 * so it has the Metronome page, and opens its sheet on the Backing page, as its count-in and mix are there and nowhere on
 * the screen. The Audience page is song details' alone, the only screen whose song an audience is shown; the pill of the
 * audience screen opens the same sheet on it.
 *
 * @param playsSongParts Whether what plays there can hold a part a song writes out note for note (a tab, a tune's
 *   melody), whose rows of the Backing page's mix are otherwise left out: the Backing screen's draft holds neither.
 */
enum class PreferencesContext(
    val pages: List<PreferencesPage>,
    val playsSongParts: Boolean = true,
) {
    SONG_DETAILS(listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.METRONOME, PreferencesPage.BACKING, PreferencesPage.AUDIENCE)),
    SONG_EDITOR(listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.METRONOME, PreferencesPage.BACKING)),
    LISTS(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS)),
    CHORD_TOOLS(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS)),
    BACKING(listOf(PreferencesPage.GENERAL, PreferencesPage.METRONOME, PreferencesPage.BACKING), playsSongParts = false),
}

/**
 * The pages [context] shows, without the ones whose feature is switched off in Settings → Features: the Song page goes
 * with the songs; the Metronome page, in song details, with the metronome, and with the song's own click taken out of its
 * toolbar, as song details then plays no click to set up, but stays on the Backing screen, whose backing plays its click
 * and count-in with the Metronome feature off too, and in the song editor as long as it plays a backing, the one thing
 * heard there; the Backing page goes with the backing tracks, and the Audience page with the audience screen, which not
 * every platform can show ([isAudienceScreenSupported]). General always stays, and so does the Chords page, since the Chords
 * and the Scales tabs name chords too.
 */
fun preferencesPages(
    context: PreferencesContext,
    userPreferences: UserPreferences?,
    isAudienceScreenSupported: Boolean,
) = context.pages.filter { page ->
    when (page) {
        PreferencesPage.GENERAL, PreferencesPage.CHORDS -> true
        PreferencesPage.SONG -> userPreferences?.areSongsEnabled != false
        PreferencesPage.METRONOME -> when (context) {
            PreferencesContext.BACKING -> true
            PreferencesContext.SONG_EDITOR -> userPreferences?.areBackingTracksEnabled != false
            else -> userPreferences?.isMetronomeEnabled != false && userPreferences?.isDockMetronomeEnabled != false
        }
        PreferencesPage.BACKING -> userPreferences?.areBackingTracksEnabled != false
        PreferencesPage.AUDIENCE -> isAudienceScreenSupported && userPreferences.isAudienceScreenOffered
    }
}
