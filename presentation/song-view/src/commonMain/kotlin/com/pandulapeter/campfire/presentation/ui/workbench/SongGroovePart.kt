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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.components.controls.CHIP_GAP
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongGrooveOpener

/**
 * The song's grooves at the head of a song's Visual page, under the Groove heading, in a row scrolling sideways: a
 * [GroovePill] for each groove the song holds, the song's first ("Automatic" where the song names none and holds no
 * other), each opening the groove sheet on it, the one song details opens ([LocalSongGrooveOpener]: its steps, swing,
 * starting point, and the song's other grooves), so that a groove is edited in one way everywhere; then New groove,
 * from the start-from picker. Which part plays which is said on the parts' heads. The time signature and the tempo are
 * the About the song sheet's, which the song editor's title opens.
 */
@Composable
internal fun SongGroovePart(
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    contentPadding: PaddingValues,
) = BackingPart(
    title = stringResource(Res.string.backing_groove),
    contentPadding = contentPadding,
) {
    val layoutDirection = LocalLayoutDirection.current
    val opener = LocalSongGrooveOpener.current
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val chips = remember(reading, builtIns) {
        grooveChipsOf(reading, songOrigin = null, grooveOrigins = emptyMap(), builtIns = builtIns, isSongs = true)
            .ifEmpty { listOf(GrooveChip(name = null, isEdited = false)) }
    }
    val automatic = stringResource(Res.string.backing_groove_automatic)
    val editLabel = stringResource(Res.string.edit_groove)
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
            end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
        ),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
    ) {
        items(chips, key = { it.name.orEmpty() }) { chip ->
            GroovePill(
                modifier = Modifier.animateItem(),
                text = chip.name ?: automatic,
                onClickLabel = editLabel,
                isEnabled = opener != null,
                onClick = { opener?.openSongGroove(chip.name.takeUnless { it == reading.style?.name }) },
            )
        }
        if (opener != null) item(key = NEW_GROOVE_KEY) { NewGrooveChip(modifier = Modifier.animateItem(), onClick = opener::startSongGroove) }
    }
}
