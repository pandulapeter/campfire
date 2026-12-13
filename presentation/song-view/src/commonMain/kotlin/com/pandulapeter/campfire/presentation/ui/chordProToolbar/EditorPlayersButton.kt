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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.players.PlayerChoiceItems
import org.jetbrains.compose.resources.painterResource

/**
 * The [EditorToolbar]'s Who it’s for menu: the instruments a directive or a section can be written for (ChordPro's
 * conditional directives, `{capo-guitar: 5}`, `{start_of_verse-ukulele}`), the one written checked, a pick rewriting the
 * line [playersLineAt] finds ([writePlayers]). The caret is read only while the menu is open, so typing never scans the
 * song for it; with nothing at the caret to take a selector its entries are disabled, the button staying, as no button
 * of the rows is ever disabled. Takes no focus, as the other menus.
 */
@Composable
internal fun EditorPlayersButton(
    modifier: Modifier = Modifier,
    label: String,
    textFieldState: TextFieldState,
) = OverflowMenu(
    modifier = modifier,
    isFocusable = false,
    button = { open ->
        EditorToolbarButton(
            label = label,
            hasMenu = true,
            icon = painterResource(Res.drawable.ic_chords),
            onClick = open,
        )
    },
) { select ->
    val text = textFieldState.text.toString()
    val caret = textFieldState.selection.min
    val line = remember(text, caret) { playersLineAt(text, caret) }
    PlayerChoiceItems(
        written = line?.selector,
        isEnabled = line != null,
        isFocusable = false,
        select = select,
        onPicked = textFieldState::writePlayers,
    )
}
