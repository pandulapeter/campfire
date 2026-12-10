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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_heard
import com.pandulapeter.campfire.presentation.resources.backing_groove_name_edited
import com.pandulapeter.campfire.presentation.resources.backing_new_groove
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.backing.isGrooveEdited
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.CHIP_GAP
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.painterResource

/**
 * The chart's grooves as one line of chips scrolling sideways, a radio group, shown only where sections play more than
 * one: the song's first, then each groove a section plays, the one picked being the groove the step grid edits and the
 * saves act on ([BackingSession.edit]). Each carries its own name and `*` while it differs from the version it was picked
 * or saved as (none for a song's own grooves, [isSongs], which have no saved version), and the one heard is marked while
 * the loop plays. A chip coming or going slides in or out of the row. Where [onNewGroove] is given (song details' groove
 * sheet) the row is always shown, even with one groove, and ends in a New groove chip.
 */
@Composable
internal fun BackingGrooveChips(
    reading: BackingDraftReading,
    edited: BackingStyle?,
    songOrigin: GrooveOrigin?,
    grooveOrigins: Map<String, GrooveOrigin>,
    grooves: BackingGrooves,
    session: BackingSession,
    startPadding: Dp,
    endPadding: Dp,
    isSongs: Boolean,
    onNewGroove: (() -> Unit)?,
) {
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val chips = remember(reading, songOrigin, grooveOrigins, builtIns, isSongs) { grooveChipsOf(reading, songOrigin, grooveOrigins, builtIns, isSongs) }
    val loop by session.player.loop.collectAsStateWithLifecycle()
    val heard by remember(loop) {
        session.player.heardBeat.map { beat -> beat?.accompanimentBar?.let { loop?.grooveAt(it) } }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(null)
    // The chips are kept while the row slides away, so that it leaves with what it showed.
    val shown = remember { ShownChips() }
    val isShown = chips.size > 1 || onNewGroove != null
    if (isShown) shown.chips = chips
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val songsGroove = stringResource(Res.string.backing_songs_groove)
        val heardDescription = stringResource(Res.string.backing_groove_heard)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).selectableGroup(),
            contentPadding = PaddingValues(start = startPadding, end = endPadding),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        ) {
            items(shown.chips, key = { it.name.orEmpty() }) { chip ->
                val isHeard = heard?.let { it.name == chip.name } == true
                val name = chip.name ?: songsGroove
                SelectableChip(
                    modifier = Modifier
                        .animateItem()
                        .semantics { if (isHeard) stateDescription = heardDescription },
                    isSelected = chip.name == (edited?.name ?: reading.style?.name),
                    role = Role.RadioButton,
                    onClick = { session.edit(chip.name.takeUnless { it == reading.style?.name }) },
                ) { contentColor ->
                    HeardMark(isHeard = isHeard, color = contentColor)
                    Text(
                        text = if (chip.isEdited && !isSongs) textResource(Res.string.backing_groove_name_edited, name) else name,
                        style = nameStyle(name, MaterialTheme.typography.labelLarge),
                        color = contentColor,
                    )
                }
            }
            if (onNewGroove != null) {
                item(key = NEW_GROOVE_KEY) { NewGrooveChip(modifier = Modifier.animateItem(), onClick = onNewGroove) }
            }
        }
    }
}

/**
 * The chip ending a row of a song's grooves (song details' groove sheet, the Visual page's head): New groove, from the
 * start-from picker.
 */
@Composable
internal fun NewGrooveChip(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(Res.string.backing_new_groove)
    CampfireTooltip(modifier = modifier, label = label) {
        SelectableChip(isSelected = false, role = Role.Button, onClick = onClick) { contentColor ->
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = label, tint = contentColor)
        }
    }
}

/** A dot before the name of the groove the loop is playing, sliding in and out as the loop moves between grooves. */
@Composable
private fun HeardMark(isHeard: Boolean, color: Color) = AnimatedVisibility(
    visible = isHeard,
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    Box(
        modifier = Modifier.padding(end = 6.dp).size(6.dp).background(color, CircleShape),
        contentAlignment = Alignment.Center,
    ) {}
}

/** A chip of [BackingGrooveChips]: the groove's [name] (none for the song's automatic style) and whether it [isEdited]. */
internal data class GrooveChip(val name: String?, val isEdited: Boolean)

/** The chips last shown, kept while the row leaves. */
private class ShownChips {
    var chips: List<GrooveChip> = emptyList()
}

/**
 * The chips of the grooves [reading] plays: the song's first (by its name, or none where the song plays the automatic
 * style), then each a section plays, edited where it differs from the version its origin names; in a song's file
 * ([isSongs]), which keeps every groove it holds, then the grooves of the song's meter nothing plays.
 */
internal fun grooveChipsOf(
    reading: BackingDraftReading,
    songOrigin: GrooveOrigin?,
    grooveOrigins: Map<String, GrooveOrigin>,
    builtIns: List<Pair<String, BackingStyle>>?,
    isSongs: Boolean = false,
): List<GrooveChip> {
    val songs = reading.style
    val grooves = if (isSongs) reading.heldGrooves.filter { it in reading.grooves || it.fits(reading.timeSignature) } else reading.grooves
    val automatic = if (songs == null && grooves.isNotEmpty()) listOf(GrooveChip(name = null, isEdited = false)) else emptyList()
    return automatic + grooves.map { groove ->
        val origin = if (groove.name == songs?.name) songOrigin else grooveOrigins[groove.name]
        GrooveChip(name = groove.name, isEdited = isGrooveEdited(style = groove, origin = origin, builtIns = builtIns))
    }
}

/** The New groove chip's key, which no groove's name can be: a name never holds a control character. */
internal const val NEW_GROOVE_KEY = "\u0000new"
