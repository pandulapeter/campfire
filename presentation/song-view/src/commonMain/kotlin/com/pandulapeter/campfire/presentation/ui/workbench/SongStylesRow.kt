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
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_automatic
import com.pandulapeter.campfire.presentation.resources.style_default_named
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.edit_style
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.CHIP_GAP
import com.pandulapeter.campfire.presentation.ui.components.fadingHorizontalEdges
import com.pandulapeter.campfire.presentation.ui.songView.StyleNameChip
import com.pandulapeter.campfire.presentation.ui.songView.StyleChipSurface
import com.pandulapeter.campfire.presentation.ui.songView.lineHeightOf
import org.jetbrains.compose.resources.painterResource

/**
 * The song's styles in one line scrolling sideways at the head of the song editor's Visual pane, each a [StyleNameChip]
 * naming it in full as the parts' heads do, in the order the song first plays them ("Automatic" the song's where it names none), then New style
 * ([onNewStyle]). Each end fades out while there are styles past it, masked, the row standing on the page or on the side
 * panel. Where [selected] is given (the side panel's row) the chips are a radio group, the style the panel
 * edits filled in the accent (the song's where null); else each is a button opening that style ([onPicked]).
 */
@Composable
internal fun SongStylesRow(
    modifier: Modifier = Modifier,
    reading: BackingDraftReading,
    styles: BackingStyles,
    session: BackingSession,
    selected: StyleRowSelection?,
    startPadding: Dp,
    endPadding: Dp,
    onPicked: (styleName: String?) -> Unit,
    onNewStyle: (() -> Unit)?,
) {
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val tabs = session.tabs
    val tunes = session.tunes
    val latestChips = remember(reading, builtIns, tabs, tunes) { songStyleChipsOf(reading, builtIns, tabs, tunes) }
    val removal = remember { StagedRemoval() }
    val chips = removal.shownFor(content = latestChips, itemKeys = { list -> list.map { it.name.orEmpty() } }, isRemoval = { from, to -> to.size < from.size })
    val heard by rememberHeardStyle(session)
    val automatic = stringResource(Res.string.backing_songs_style_automatic)
    val editLabel = stringResource(Res.string.edit_style)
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
            // The song's default says so before its name, as the automatic style does while the song has none.
            val styleName = chip.name
            val name = when (styleName) {
                null -> automatic
                reading.style?.name -> textResource(Res.string.style_default_named, styleName)
                else -> styleName
            }
            val isSelected = selected?.let { chip.name == (it.styleName ?: reading.style?.name) }
            StyleNameChip(
                modifier = Modifier.animateItem().fadingWithRemoval(chip.name.orEmpty(), removal),
                name = name,
                style = style,
                // Its name alone, the row being headed Styles; the parts' chips say which style a part plays.
                description = name,
                clickLabel = editLabel.takeIf { selected == null },
                isSelected = isSelected,
                isHeard = heard?.let { it.name == chip.name } == true,
                onClick = { onPicked(chip.name.takeUnless { it == reading.style?.name }) },
            )
        }
        if (onNewStyle != null) item(key = NEW_STYLE_KEY) { NewStyleRowChip(modifier = Modifier.animateItem(), onClick = onNewStyle) }
    }
}

/** Which style a selectable [SongStylesRow] shows picked: [styleName], or the song's where null. */
internal data class StyleRowSelection(val styleName: String?)

/** The song's styles the row lists: every one it holds ([styleChipsOf]), or the automatic style alone where it holds none. */
internal fun songStyleChipsOf(
    reading: BackingDraftReading,
    builtIns: List<Pair<String, BackingStyle>>?,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune>,
) = styleChipsOf(reading, songOrigin = null, styleOrigins = emptyMap(), builtIns = builtIns, tabs = tabs, tunes = tunes, isSongs = true)
    .ifEmpty { listOf(StyleChip(name = null, isEdited = false)) }

/** New style at the end of the row: an outlined chip of the styles' height holding a plus. */
@Composable
private fun NewStyleRowChip(modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(Res.string.backing_new_style)
    CampfireTooltip(modifier = modifier, label = label) {
        StyleChipSurface(description = label, clickLabel = null, isSelected = null, onClick = onClick) {
            Icon(
                modifier = Modifier.size(lineHeightOf(MaterialTheme.typography.titleSmall)),
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = null,
            )
        }
    }
}
