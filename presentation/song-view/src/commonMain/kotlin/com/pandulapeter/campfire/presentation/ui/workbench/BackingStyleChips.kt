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

import com.pandulapeter.campfire.presentation.ui.components.list.fadingWithRemoval
import com.pandulapeter.campfire.presentation.ui.components.list.StagedRemoval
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
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_heard
import com.pandulapeter.campfire.presentation.resources.backing_style_name_edited
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.style_default_named
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.isStyleEdited
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.CHIP_GAP
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import org.jetbrains.compose.resources.painterResource

/**
 * The chart's styles as one line of chips scrolling sideways, a radio group, shown only where sections play more than
 * one, in the order the song first plays them, the one picked being the style the step grid edits and the
 * saves act on ([BackingSession.edit]). Each carries its own name and `*` while it differs from the version it was picked
 * or saved as (none for a song's own styles, [isSongs], which have no saved version; a song's default is led by Default
 * instead), and the one heard is marked while
 * the loop plays. A chip coming or going slides in or out of the row. Where [onNewStyle] is given (a song's style
 * sheet) the row is always shown, even with one style, and ends in a New style chip.
 */
@Composable
internal fun BackingStyleChips(
    reading: BackingDraftReading,
    edited: BackingStyle?,
    songOrigin: StyleOrigin?,
    styleOrigins: Map<String, StyleOrigin>,
    styles: BackingStyles,
    session: BackingSession,
    startPadding: Dp,
    endPadding: Dp,
    isSongs: Boolean,
    onNewStyle: (() -> Unit)?,
) {
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val tabs = session.tabs
    val tunes = session.tunes
    val chips = remember(reading, songOrigin, styleOrigins, builtIns, tabs, tunes, isSongs) {
        styleChipsOf(reading, songOrigin, styleOrigins, builtIns, tabs, tunes, isSongs)
    }
    val heard by rememberHeardStyle(session)
    // The chips are kept while the row slides away, so that it leaves with what it showed.
    val shown = remember { ShownChips() }
    val isShown = chips.size > 1 || onNewStyle != null
    if (isShown) shown.chips = chips
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val removal = remember { StagedRemoval() }
        val listedChips = removal.shownFor(content = shown.chips, itemKeys = { list -> list.map { it.name.orEmpty() } }, isRemoval = { from, to -> to.size < from.size })
        val songsStyle = stringResource(Res.string.style_default)
        val heardDescription = stringResource(Res.string.backing_style_heard)
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).selectableGroup(),
            contentPadding = PaddingValues(start = startPadding, end = endPadding),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
        ) {
            items(listedChips, key = { it.name.orEmpty() }) { chip ->
                val isHeard = heard?.let { it.name == chip.name } == true
                val name = chip.name ?: songsStyle
                // A song's default says so before its name, as the rows of its styles on the page do.
                val isNamedDefault = isSongs && chip.name != null && chip.name == reading.style?.name
                SelectableChip(
                    modifier = Modifier
                        .animateItem()
                        .fadingWithRemoval(chip.name.orEmpty(), removal)
                        .semantics { if (isHeard) stateDescription = heardDescription },
                    isSelected = chip.name == (edited?.name ?: reading.style?.name),
                    role = Role.RadioButton,
                    onClick = { session.edit(chip.name.takeUnless { it == reading.style?.name }) },
                ) { contentColor ->
                    HeardMark(isHeard = isHeard, color = contentColor)
                    Text(
                        text = when {
                            isNamedDefault -> textResource(Res.string.style_default_named, name)
                            chip.isEdited && !isSongs -> textResource(Res.string.backing_style_name_edited, name)
                            else -> name
                        },
                        // A sentence around the name reads in the app's direction, the name isolated in it.
                        style = if (isNamedDefault) MaterialTheme.typography.labelLarge else nameStyle(name, MaterialTheme.typography.labelLarge),
                        color = contentColor,
                    )
                }
            }
            if (onNewStyle != null) {
                item(key = NEW_STYLE_KEY) { NewStyleChip(modifier = Modifier.animateItem(), onClick = onNewStyle) }
            }
        }
    }
}

/**
 * The chip ending the row of a song's styles in its style sheet: New style, from the start-from picker.
 */
@Composable
private fun NewStyleChip(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(Res.string.backing_new_style)
    CampfireTooltip(modifier = modifier, label = label) {
        SelectableChip(isSelected = false, role = Role.Button, onClick = onClick) { contentColor ->
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = label, tint = contentColor)
        }
    }
}

/** A dot before the name of the style the loop is playing, sliding in and out as the loop moves between styles. */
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

/** A chip of [BackingStyleChips]: the style's [name] (none for the song's automatic style) and whether it [isEdited]. */
internal data class StyleChip(val name: String?, val isEdited: Boolean)

/** The chips last shown, kept while the row leaves. */
private class ShownChips {
    var chips: List<StyleChip> = emptyList()
}

/**
 * The chips of the styles [reading] plays, the song's (of no name where it plays the automatic style) among them, each
 * edited where it differs from the version its origin names; in a song's file ([isSongs]), which keeps every style it
 * holds, the styles nothing plays too, whatever their meter: one a section's new meter left behind is still found,
 * given to a section of its meter, or removed. They stand in the order the backing first plays them, its tabs
 * read for [tabs] and its ABC tunes being [tunes], as the loop's are; those it plays nowhere follow, the song's first.
 */
internal fun styleChipsOf(
    reading: BackingDraftReading,
    songOrigin: StyleOrigin?,
    styleOrigins: Map<String, StyleOrigin>,
    builtIns: List<Pair<String, BackingStyle>>?,
    tabs: TabPlayer? = null,
    tunes: Map<Int, PlayableTune> = emptyMap(),
    isSongs: Boolean = false,
): List<StyleChip> {
    val songs = reading.style
    val styles = if (isSongs) reading.heldStyles else reading.styles
    val automatic = if (songs == null && styles.isNotEmpty()) listOf(StyleChip(name = null, isEdited = false)) else emptyList()
    val chips = automatic + styles.map { style ->
        val origin = if (style.name == songs?.name) songOrigin else styleOrigins[style.name]
        StyleChip(name = style.name, isEdited = isStyleEdited(style = style, origin = origin, builtIns = builtIns))
    }
    if (chips.size < 2) return chips
    val played = songGridBackingOf(reading.song, reading.text, builtIns, tabs, tunes)?.styleNamesInPlayOrder().orEmpty()
    return chips.sortedBy { chip -> played.indexOf(chip.name).let { if (it < 0) played.size else it } }
}

/** The New style chip's key, which no style's name can be: a name never holds a control character. */
internal const val NEW_STYLE_KEY = "\u0000new"
