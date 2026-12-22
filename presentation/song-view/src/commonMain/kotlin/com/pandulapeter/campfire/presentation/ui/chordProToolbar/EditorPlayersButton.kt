/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.song_editor_players
import com.pandulapeter.campfire.presentation.resources.song_editor_players_for
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.players.PlayerChoiceItems
import com.pandulapeter.campfire.presentation.ui.players.WritingFor
import com.pandulapeter.campfire.presentation.ui.players.instrumentWrittenFor
import org.jetbrains.compose.resources.painterResource

/**
 * Who it’s for, the editor's one setting of who what it starts is written for ([writingFor]), on the quick button rows and
 * at the end of the Visual pane's song alike: its icon, and once an instrument is picked that instrument's name beside
 * it, so the setting is seen at a glance without a colour of its own; its tooltip names it too. The menu checks the
 * setting. Takes no focus, as the other menus of the rows.
 */
@Composable
internal fun EditorPlayersButton(
    modifier: Modifier = Modifier,
    writingFor: WritingFor,
) {
    val selector = writingFor.selector
    val instrument = instrumentWrittenFor(selector)?.let { instrumentLabel(it) }
    OverflowMenu(
        modifier = modifier,
        isFocusable = false,
        button = { open ->
            EditorToolbarButton(
                label = instrument?.let { textResource(Res.string.song_editor_players_for, it) } ?: stringResource(Res.string.song_editor_players),
                hasMenu = true,
                icon = painterResource(Res.drawable.ic_chords),
                text = instrument,
                onClick = open,
            )
        },
    ) { select ->
        PlayerChoiceItems(written = selector, isFocusable = false, select = select, onPicked = writingFor::pick)
    }
}
