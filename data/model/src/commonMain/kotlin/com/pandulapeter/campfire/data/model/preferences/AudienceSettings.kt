/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * How the audience screen looks and what of a song it leaves out.
 *
 * @param isLight Whether its page is dark words on white, for a lit room, rather than light ones on black, whatever
 * [UserPreferences.uiMode] is.
 * @param areChordsShown Whether it has the chords, as they sound, and the comments besides the words: a page for the band
 * rather than for the room. Whether the performer's own page has them is another matter ([UserPreferences.areChordsEnabled]).
 * @param areSectionNamesShown Whether the song's sections are named. Off, a section that is only its name is not on it.
 * @param areWordlessSectionsShown Whether a section with nothing to sing in it, such as a solo, is named. Only while
 * [areSectionNamesShown].
 * @param isTitleShown Whether the song's title is over its first page. A page with no words shows it alone either way.
 * @param isPlayedSectionHighlighted Whether the section a backing plays stands out from the rest of the page. Only while
 * [UserPreferences.areBackingTracksEnabled].
 */
data class AudienceSettings(
    val isLight: Boolean = false,
    val areChordsShown: Boolean = false,
    val areSectionNamesShown: Boolean = true,
    val areWordlessSectionsShown: Boolean = true,
    val isTitleShown: Boolean = true,
    val isPlayedSectionHighlighted: Boolean = true,
)
