/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_chord_color
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_key_change
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_text_color
import com.pandulapeter.campfire.presentation.resources.visual_change_chord_color
import com.pandulapeter.campfire.presentation.resources.visual_change_chord_color_ends
import com.pandulapeter.campfire.presentation.resources.visual_change_key_change
import com.pandulapeter.campfire.presentation.resources.visual_change_text_color
import com.pandulapeter.campfire.presentation.resources.visual_change_text_color_ends
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.CHORDPRO_COLOR_NAMES

/**
 * What a change's chip on the Visual pane says, named for what it sets ("90 BPM", "3/4", "Key change · +2", "Key: G",
 * "Text color: red", "Text color ends"): a key in the reader's [notation], a colour by the name the quick buttons give it,
 * else as written.
 */
@Composable
internal fun changeLabelOf(change: Change, notation: ChordNotation): String = when (change.setting) {
    Change.Setting.TEMPO -> stringResource(Res.string.song_details_tempo, change.value)
    Change.Setting.TIME -> change.value
    Change.Setting.KEY_CHANGE -> stringResource(Res.string.visual_change_key_change, change.value.isolatedLeftToRight())
    Change.Setting.KEY -> textResource(Res.string.song_details_key_change, ChordProNotation.shownName(change.value, notation))
    Change.Setting.TEXT_COLOR -> if (change.value.isEmpty()) {
        stringResource(Res.string.visual_change_text_color_ends)
    } else {
        textResource(Res.string.visual_change_text_color, colorNameOf(change.value))
    }
    Change.Setting.CHORD_COLOR -> if (change.value.isEmpty()) {
        stringResource(Res.string.visual_change_chord_color_ends)
    } else {
        textResource(Res.string.visual_change_chord_color, colorNameOf(change.value))
    }
}

/** What a change's sheet is titled, the quick buttons' name for what it sets. */
@Composable
internal fun changeTitleOf(setting: Change.Setting): String = stringResource(
    when (setting) {
        Change.Setting.TEMPO -> Res.string.song_editor_insert_tempo
        Change.Setting.TIME -> Res.string.metronome_time_signature
        Change.Setting.KEY_CHANGE -> Res.string.song_editor_insert_key_change
        Change.Setting.KEY -> Res.string.song_editor_insert_key
        Change.Setting.TEXT_COLOR -> Res.string.song_editor_insert_text_color
        Change.Setting.CHORD_COLOR -> Res.string.song_editor_insert_chord_color
    },
)

/** The name the quick buttons give the ChordPro colour [value], or [value] as written where they offer none of it. */
@Composable
private fun colorNameOf(value: String) = CHORDPRO_COLOR_NAMES.firstOrNull { it.second.equals(value, ignoreCase = true) }?.let { stringResource(it.first) } ?: value
