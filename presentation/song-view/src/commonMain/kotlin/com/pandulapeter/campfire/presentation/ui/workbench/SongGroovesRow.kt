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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.CHIP_GAP
import com.pandulapeter.campfire.presentation.ui.components.fadingHorizontalEdges
import com.pandulapeter.campfire.presentation.ui.songView.GrooveNameChip
import com.pandulapeter.campfire.presentation.ui.songView.GrooveChipSurface
import com.pandulapeter.campfire.presentation.ui.songView.lineHeightOf
import org.jetbrains.compose.resources.painterResource

/**
 * The song's grooves in one line scrolling sideways at the head of the song editor's Visual pane, each a [GrooveNameChip]
 * naming it in full as the parts' heads do (the song's first, "Automatic" where the song names none), then New groove
 * ([onNewGroove]). Each end fades out while there are grooves past it, masked, the row standing on the page or on the side
 * panel. Where [selected] is given (the side panel's row) the chips are a radio group, the groove the panel
 * edits filled in the accent (the song's where null); else each is a button opening that groove ([onPicked]).
 */
@Composable
internal fun SongGroovesRow(
    modifier: Modifier = Modifier,
    reading: BackingDraftReading,
    grooves: BackingGrooves,
    session: BackingSession,
    selected: GrooveRowSelection?,
    startPadding: Dp,
    endPadding: Dp,
    onPicked: (groove: String?) -> Unit,
    onNewGroove: (() -> Unit)?,
) {
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val chips = remember(reading, builtIns) { songGrooveChipsOf(reading, builtIns) }
    val heard by rememberHeardGroove(session)
    val automatic = stringResource(Res.string.backing_songs_groove_automatic)
    val editLabel = stringResource(Res.string.edit_groove)
    val style = MaterialTheme.typography.titleSmall
    val listState = rememberLazyListState()
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .fadingHorizontalEdges(listState)
            .then(if (selected != null) Modifier.selectableGroup() else Modifier),
        state = listState,
        contentPadding = PaddingValues(start = startPadding, end = endPadding),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(chips, key = { it.name.orEmpty() }) { chip ->
            val name = chip.name ?: automatic
            val isSelected = selected?.let { chip.name == (it.groove ?: reading.style?.name) }
            GrooveNameChip(
                modifier = Modifier.animateItem(),
                name = name,
                style = style,
                // Its name alone, the row being headed Grooves; the parts' chips say which groove a part plays.
                description = name,
                clickLabel = editLabel.takeIf { selected == null },
                isSelected = isSelected,
                isHeard = heard?.let { it.name == chip.name } == true,
                onClick = { onPicked(chip.name.takeUnless { it == reading.style?.name }) },
            )
        }
        if (onNewGroove != null) item(key = NEW_GROOVE_KEY) { NewGrooveRowChip(modifier = Modifier.animateItem(), onClick = onNewGroove) }
    }
}

/** Which groove a selectable [SongGroovesRow] shows picked: [groove], or the song's where null. */
internal data class GrooveRowSelection(val groove: String?)

/** The song's grooves the row lists: every one it holds ([grooveChipsOf]), or the automatic style alone where it holds none. */
internal fun songGrooveChipsOf(reading: BackingDraftReading, builtIns: List<Pair<String, BackingStyle>>?) =
    grooveChipsOf(reading, songOrigin = null, grooveOrigins = emptyMap(), builtIns = builtIns, isSongs = true)
        .ifEmpty { listOf(GrooveChip(name = null, isEdited = false)) }

/** New groove at the end of the row: an outlined chip of the grooves' height holding a plus. */
@Composable
private fun NewGrooveRowChip(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(Res.string.backing_new_groove)
    CampfireTooltip(modifier = modifier, label = label) {
        GrooveChipSurface(description = label, clickLabel = null, isSelected = null, onClick = onClick) {
            Icon(
                modifier = Modifier.size(lineHeightOf(MaterialTheme.typography.titleSmall)),
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = null,
            )
        }
    }
}
