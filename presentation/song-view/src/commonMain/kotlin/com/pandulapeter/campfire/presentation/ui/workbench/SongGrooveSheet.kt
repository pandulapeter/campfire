/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingVerticalEdges
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetContentScope
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController

/**
 * Song details' groove sheet: the groove a song's [session] edits, over the song's own grids, and nothing else of the
 * song. Pinned under its header, the workbench's transport ([BackingTopControls]: Undo, Redo, the click, and play and
 * stop) in one row, with no menu and no Visual / Text choice; scrolling under it, the groove part alone
 * ([BackingEditedGroove]): no time signature (the chart's, edited in the song editor), tempo, key, or chart. Space plays
 * and stops the loop, as on the song's screen. What the session writes stays in it until the sheet closes, which its
 * host writes ([onDismiss]).
 */
@Composable
fun SongGrooveSheet(
    session: BackingSession,
    grooves: BackingGrooves,
    controller: MetronomeController,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = stringResource(Res.string.edit_groove),
    keyShortcut = KeyShortcut.PLAY to session::toggle,
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    SongGrooveSheetContent(session = session, grooves = grooves, controller = controller, contentPadding = contentPadding)
}

/** The transport pinned and the groove scrolling under it, once the session's text is read. */
@Composable
private fun BottomSheetContentScope.SongGrooveSheetContent(
    session: BackingSession,
    grooves: BackingGrooves,
    controller: MetronomeController,
    contentPadding: PaddingValues,
) {
    val player = session.player
    val settledText by session.draft.settled.collectAsStateWithLifecycle()
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val isClickSounding by player.isClickSounding.collectAsStateWithLifecycle()
    val clickBeat = rememberClickBeat(controller = controller, isClickSounding = isClickSounding)
    val edits = remember(session) { BackingEdits(session) }
    val editedGroove by session.editedGroove.collectAsStateWithLifecycle()
    // The song's text is read as the sheet opens, which shows only its header for that moment.
    val settled = settledText ?: return
    val reading = remember(session, settled) { session.draft.readingOf(settled) }
    val style = reading.grooveNamed(editedGroove)
    val grid = remember(style) { style?.let(::stepGridOf) }
    BackingTopControls(
        session = session,
        isPlaying = isPlaying,
        isClickSounding = isClickSounding,
        clickBeat = clickBeat,
        contentPadding = PaddingValues(),
        isHistoryShown = true,
        menu = {},
        viewToggle = {},
    )
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingVerticalEdges(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding.only(bottom = true))
            .padding(top = 8.dp),
    ) {
        BackingEditedGroove(
            session = session,
            grooves = grooves,
            reading = reading,
            style = style,
            grid = grid,
            edits = edits,
            isTimeSignatureShown = false,
            contentPadding = PaddingValues(),
        )
    }
}
