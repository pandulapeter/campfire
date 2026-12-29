/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_section

/**
 * The chord lane under the step grid, a chart of the draft's sections: each its name (with the times it plays), its pencil
 * opening its sheet, then its bars a row per written line as a chart prints them, wrapping where the width needs, the bar
 * being heard lit and filling as its beats are heard ([readBeat]; what the loop has played dimmed, [LaneSection]), and
 * Add bar after its last; before every section and after the last the chart's plus on a hairline ([AddHereLine]), adding
 * a section there named from the usual names ([SectionNameMenu], `onSectionAdded` given its place). Its head, the key, is the Backing screen's `BackingChartPart`. A
 * section's bars are as wide as its widest ([laneSectionLayoutOf]), so a name a transposition lengthens widens them all
 * rather than being cut; a bar draws the repeat signs on its edges. A bar opens its sheet ([BackingBarSheet]). The bars run from the left in every language, as the
 * step grid's time does, the names, tooltips, and the title in the app's direction. With no [edits], under read only mode, it
 * is only read. A song's chart is drawn with its words instead (`ui/visual`'s `VisualSong`).
 */
@Composable
fun BackingChordLane(
    modifier: Modifier = Modifier,
    lane: ChordLane,
    songStyle: String?,
    sectionDragScroll: SectionDragScroll,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    notation: ChordNotation,
    edits: ChordLaneActions?,
) = Column(modifier = modifier.fillMaxWidth()) {
    val currentSections by rememberUpdatedState(lane.sections)
    val section = @Composable { index: Int, head: Modifier, handle: Modifier, isReorderable: Boolean ->
        // In the section's own place, so that the line before it moves with it as a part's gap does on the Visual pane.
        AddSectionHere(at = index, onSectionAdded = edits?.onSectionAdded)
        LaneSection(
            lane = lane,
            index = index,
            names = null,
            songStyle = songStyle,
            isBackingShown = true,
            readLitBar = readLitBar,
            readLitPass = readLitPass,
            readBeat = readBeat,
            headModifier = head,
            handleModifier = handle,
            isReorderable = isReorderable,
            isTimingNamed = true,
            notation = notation,
            onBarClicked = edits?.onBarClicked,
            onBarAdded = edits?.onBarAdded,
            onSectionClicked = edits?.onSectionClicked,
        )
    }
    ReorderableSections(
        items = { currentSections },
        sectionDragScroll = sectionDragScroll,
        onMoved = edits?.onSectionMoved,
        section = { index, _, head, handle, isReorderable -> section(index, head, handle, isReorderable) },
    )
    AddSectionHere(at = lane.sections.size, onSectionAdded = edits?.onSectionAdded)
}

/** The chart's plus on a hairline ([AddHereLine]) at the lane's place [at]: a section named from the usual names lands there. */
@Composable
private fun AddSectionHere(at: Int, onSectionAdded: ((at: Int, label: String?) -> Unit)?) = AnimatedVisibility(
    visible = onSectionAdded != null,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    AddHereLine { button ->
        SectionNameMenu(
            title = stringResource(Res.string.backing_add_section),
            button = button,
            onPicked = { onSectionAdded?.invoke(at, it) },
        )
    }
}

/** What the Backing screen's chart ([BackingChordLane]) can be changed by. */
class ChordLaneActions(
    val onBarClicked: (Int) -> Unit,
    val onBarAdded: (section: Int) -> Unit,
    val onSectionClicked: (Int) -> Unit,
    val onSectionAdded: (at: Int, label: String?) -> Unit,
    val onSectionMoved: (section: Int, offset: Int) -> Unit,
)
