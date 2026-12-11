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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_grooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongGrooveOpener

/**
 * The song's grooves at the head of a song's Visual page, under the Grooves heading ([SongGroovesRow]), each opening the
 * groove sheet on it ([LocalSongGrooveOpener]: its steps, swing, Reset, and the song's
 * other grooves), so that a groove is edited in one way everywhere; then New groove, from the start-from picker. Which
 * part plays which is said on the parts' heads. The time signature and the tempo are the About the song sheet's, which
 * the song editor's title opens.
 */
@Composable
internal fun SongGroovePart(
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    session: BackingSession,
    contentPadding: PaddingValues,
) = BackingPart(
    title = stringResource(Res.string.backing_grooves),
    contentPadding = contentPadding,
) {
    val layoutDirection = LocalLayoutDirection.current
    val opener = LocalSongGrooveOpener.current
    SongGroovesRow(
        reading = reading,
        grooves = grooves,
        session = session,
        selected = null,
        startPadding = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
        endPadding = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
        onPicked = { groove -> opener?.openSongGroove(groove) },
        onNewGroove = opener?.let { it::startSongGroove },
    )
}
