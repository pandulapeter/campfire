/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.players

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_tab_any_instrument
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.tabs.instrumentOfSelector
import com.pandulapeter.campfire.presentation.ui.tabs.sheetMusicInstruments

/**
 * One answer to who a directive or a part of the song is for (ChordPro's conditional directives): [selector] is what is
 * written after its name, an instrument's own id, or null for any instrument, which writes none.
 */
internal class PlayerChoice(val selector: String?, val label: String)

/**
 * The answers the Shortcuts' Who it’s for menu and a part's sheet on the Visual pane offer, in the Sheet music button's
 * order and words: any instrument, then every instrument but Other ([sheetMusicInstruments]).
 */
@Composable
internal fun playerChoices(): List<PlayerChoice> = listOf(PlayerChoice(selector = null, label = stringResource(Res.string.song_editor_tab_any_instrument))) +
    sheetMusicInstruments.map { PlayerChoice(selector = it.id, label = instrumentLabel(it)) }

/**
 * Whether a line with [written] as its selector (`guitar`, `guitar!`, or null for none) is for the players [choice]
 * names (an instrument's id, null for any instrument): a selector naming the instrument by another of its names
 * (`piano`) is that instrument's, and a negated one, which is for everybody but some players, is no choice's.
 */
internal fun isWrittenFor(written: String?, choice: String?): Boolean = when {
    written == null -> choice == null
    written.endsWith(NEGATION) -> false
    else -> choice != null && instrumentOfSelector(written)?.takeIf { it != UserPreferences.Instrument.OTHER }?.id == choice
}

/** The instrument a selector [written] on a line names for its title ("Verse 1 · Guitar"), null for none, a negated one, or Other. */
internal fun instrumentWrittenFor(written: String?): UserPreferences.Instrument? = written
    ?.takeUnless { it.endsWith(NEGATION) }
    ?.let(::instrumentOfSelector)
    ?.takeIf { it != UserPreferences.Instrument.OTHER }

private const val NEGATION = '!'
