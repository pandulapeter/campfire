/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.isolatedInAppDirection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_svg_not_shown
import com.pandulapeter.campfire.presentation.resources.tab_notice_hidden
import com.pandulapeter.campfire.presentation.resources.tab_notice_hidden_instrument
import com.pandulapeter.campfire.presentation.resources.tab_notice_not_moved
import com.pandulapeter.campfire.presentation.resources.tab_notice_not_moved_instrument
import com.pandulapeter.campfire.presentation.resources.tab_notice_octave_down
import com.pandulapeter.campfire.presentation.resources.tab_notice_octave_up
import com.pandulapeter.campfire.presentation.resources.tab_notice_other_instrument
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentTuning

/**
 * How the tabs of a song are shown to one reader: the [player] they are chosen for and moved to, and the [labels] what
 * was done to them is said in. The [player] also picks the notation written for an instrument (`{start_of_abc-piano}`).
 *
 * Equal to another of the same reader ([tabPlayerOf] hands back the same [player] for one), so a song's model built on an
 * earlier open is found again by its inputs.
 */
data class TabReading(val player: TabPlayer, val labels: TabNoticeLabels)

/**
 * [text] as the reader reads it: the directives and sections written for their instrument kept, the ones for another
 * left out (`ChordProConditionals.resolved`), every line where the file has it. It is what a screen showing the song to
 * the reader hands every reader of its text, so that what is drawn, played, and stepped through is one song.
 */
fun TabReading.readerTextOf(text: String) = ChordProConditionals.resolved(text, player.selectors)

/** [text] as the reader of [tabs] reads it ([readerTextOf]), as written until the reader is known. */
@Composable
fun rememberReaderText(text: String?, tabs: TabReading?) = remember(text, tabs) { text?.let { tabs?.readerTextOf(it) ?: it } }

/**
 * The [TabReading] of the reader [preferences] describe, null until they are read. The same one is given back for as
 * long as the instrument, its tuning, the chord notation and the app's language stay what they are, since a song is
 * moved again whenever it changes.
 */
@Composable
fun rememberTabReading(preferences: UserPreferences?): TabReading? {
    val labels = rememberTabNoticeLabels()
    preferences ?: return null
    val instrument = preferences.instrument
    val tuning = preferences.instrumentTuning
    val notation = preferences.chordSpelling.notation.toChordNotation()
    return remember(instrument, tuning, notation, labels) { tabReadingOf(preferences = preferences, labels = labels) }
}

/** The [TabReading] of the reader [preferences] describe, telling what was done to the tabs in [labels]. */
fun tabReadingOf(preferences: UserPreferences, labels: TabNoticeLabels) = TabReading(
    player = tabPlayerOf(preferences.instrument, preferences.instrumentTuning, preferences.chordSpelling.notation.toChordNotation()),
    labels = labels,
)

/** The [TabNoticeLabels] in the app's language, in whose direction each is set apart: they are drawn and printed among the song's lines. */
@Composable
fun rememberTabNoticeLabels(): TabNoticeLabels {
    val instruments = UserPreferences.Instrument.entries.associate { instrument -> instrument.id to instrumentLabel(instrument) }
    val octaveUp = stringResource(Res.string.tab_notice_octave_up).isolatedInAppDirection()
    val octaveDown = stringResource(Res.string.tab_notice_octave_down).isolatedInAppDirection()
    val otherInstrument = plainTextResource(Res.string.tab_notice_other_instrument, INSTRUMENT).isolatedInAppDirection()
    val notMoved = stringResource(Res.string.tab_notice_not_moved).isolatedInAppDirection()
    val notMovedInstrument = plainTextResource(Res.string.tab_notice_not_moved_instrument, INSTRUMENT).isolatedInAppDirection()
    val hidden = stringResource(Res.string.tab_notice_hidden).isolatedInAppDirection()
    val hiddenInstrument = plainTextResource(Res.string.tab_notice_hidden_instrument, INSTRUMENT).isolatedInAppDirection()
    val svgNotShown = stringResource(Res.string.song_details_svg_not_shown).isolatedInAppDirection()
    return remember(instruments, octaveUp, octaveDown, otherInstrument, notMoved, notMovedInstrument, hidden, hiddenInstrument, svgNotShown) {
        TabNoticeLabels(
            octaveUp = octaveUp,
            octaveDown = octaveDown,
            otherInstrument = otherInstrument,
            notMoved = notMoved,
            notMovedInstrument = notMovedInstrument,
            hidden = hidden,
            hiddenInstrument = hiddenInstrument,
            instruments = instruments,
            svgNotShown = svgNotShown,
        )
    }
}
