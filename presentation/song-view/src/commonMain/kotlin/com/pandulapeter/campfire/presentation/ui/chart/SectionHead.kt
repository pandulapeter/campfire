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

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import com.pandulapeter.campfire.presentation.ui.components.bleedHorizontally
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.HEADER_GAP
import com.pandulapeter.campfire.presentation.ui.songView.SECTION_GAP
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.resources.backing_section_edit
import com.pandulapeter.campfire.presentation.resources.backing_section_pass
import com.pandulapeter.campfire.presentation.resources.backing_section_passes
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.ic_visibility_off
import com.pandulapeter.campfire.presentation.ui.components.DragHandle
import com.pandulapeter.campfire.presentation.ui.components.controls.HEADER_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.songView.HEADER_ELEVATION
import com.pandulapeter.campfire.presentation.ui.songView.HEADER_HORIZONTAL_PADDING
import com.pandulapeter.campfire.presentation.ui.songView.LocalTabProblems
import com.pandulapeter.campfire.presentation.ui.songView.at
import com.pandulapeter.campfire.presentation.ui.songView.sectionContainerColor
import org.jetbrains.compose.resources.painterResource

/**
 * A section, head and bars, lifted off the lane while it is dragged, as a setlist's row is.
 *
 * At rest the card is clear, so that what the screen draws behind its page (the Backing screen's halo around its play
 * button) is not cut out by every section. Lifted, it sets out from the page's own background rather than from clear: a
 * shadow is drawn under the whole shape, so under a fill still fading in from clear the first frames of the lift would
 * show it through the card, its rim around the section reading as a border. Opaque from the lift's first frame, only
 * the card's edge casts it. The fill is a progress rather than an animated color, so it follows a theme change at once
 * instead of chasing it.
 *
 * The lift and the drop take [LIFT_DURATION_MILLIS], slower than a setlist's row: a section is a large card whose whole
 * fill changes tone, which a quick fade turns into a flash. The shadow keeps the fill's pace, so the two read as one
 * lift; the drag itself follows the finger from the first frame.
 *
 * The card reaches [SECTION_CARD_OUTSET] into the page's margin on either side: a line's backdrop and the change line before
 * its first letter stand just past the section's edges. It clips nothing, as a stroke drawn on the section may reach past it.
 */
@Composable
internal fun DraggedSection(
    isDragging: Boolean,
    content: @Composable () -> Unit,
) {
    val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, tween(LIFT_DURATION_MILLIS, easing = FastOutSlowInEasing))
    val lift by animateFloatAsState(if (isDragging) 1f else 0f, tween(LIFT_DURATION_MILLIS, easing = FastOutSlowInEasing))
    val shape = MaterialTheme.shapes.medium
    Column(
        modifier = Modifier
            .bleedHorizontally(SECTION_CARD_OUTSET)
            .shadow(elevation = elevation, shape = shape, clip = false)
            .background(if (lift == 0f) Color.Transparent else lerp(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surfaceContainerHigh, lift), shape)
            .fillMaxWidth()
            .padding(horizontal = SECTION_CARD_OUTSET),
    ) {
        content()
    }
}

/**
 * A section's name over its bars, in the pill song details heads a section by: the times it plays beside it where it
 * plays more than once (the pass heard, while it plays), an eye crossed out before it where it is hidden ([isHidden]),
 * how far it has played filling the pill ([progress], null where nothing plays it), under the pill its [notes], the [styleName] it plays
 * where that is not the song's, and its [timing] where it has a tempo or a time signature of its own, the handle it is dragged by leading the row while there is another section, and right after the pill the
 * pencil that opens its sheet, the head's only button, so that its ripple is its own and never reaches into the bars, and
 * so that in a window of any width it is found by the name it edits rather than at the far edge. Lit while one of its
 * bars is heard. After the pencil, where the song's backing plays from it ([place], the song editor's Visual pane), song
 * details' play button and style chip ([SectionHeadControls]), the stop mark while the backing plays from it; on a line
 * of their own under the pill in a narrow window. Add backing, where the part plays nothing and can be given backing
 * ([backingOffer], [AddBackingMenu]), stands where its notes do, under the pill: the note naming the bars it is played
 * over takes its place once it has them. A right click on the head opens its sheet too, as one on a song's row opens its menu.
 */
@Composable
internal fun SectionHead(
    modifier: Modifier,
    handleModifier: Modifier,
    title: String,
    passes: Int?,
    styleName: String?,
    timing: String?,
    litPass: Int?,
    isLit: Boolean,
    isReorderable: Boolean,
    isHidden: Boolean,
    notes: List<HeadNote>,
    progress: State<Float?>?,
    onEdit: (() -> Unit)?,
    place: BackingPlace? = null,
    backingOffer: BackingOffer? = null,
) {
    // Composed for a part that can be given backing too, so that the play and style chips travel in as it lands.
    val hasControls = LocalGridBacking.current != null && (place != null || backingOffer != null) || LocalTabProblems.current.at(place).isNotEmpty()
    val isNarrow = isSectionHeadNarrow()
    SectionName(
        // As far from what comes before it as song details keeps its sections apart, and its header from its content, so
        // that a part's head never crowds the lines, grid, or comment above it, nor the bars under it.
        modifier = Modifier.fillMaxWidth().padding(top = SECTION_GAP, bottom = HEADER_GAP).then(if (onEdit == null) Modifier else Modifier.onContextClick(onEdit)).then(modifier),
        title = title,
        passes = passes,
        // The style chip names it, and a hidden grid's is named by the chips of the parts played over it.
        styleName = styleName.takeUnless { hasControls },
        timing = timing,
        litPass = litPass,
        isLit = isLit,
        isHidden = isHidden,
        notes = notes,
        noteAction = backingOffer?.let { offer -> { AddBackingMenu(offer = offer, title = title, style = MaterialTheme.typography.titleSmall) } },
        progress = progress,
        controls = if (hasControls && isNarrow) {
            { SectionHeadControls(place = place, isHidden = isHidden, isOnOwnLine = true) }
        } else {
            null
        },
        handle = {
            // The handle leads the head, as a setlist row's does at its edge, and its width comes and goes with it so the
            // name slides over rather than jumping when the last but one section is removed. A node of its own, so that
            // the heading is not read with it.
            AnimatedVisibility(
                visible = isReorderable,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                // The gap to the pill is the handle's, so that a lone section's pill starts at its bars' edge.
                DragHandle(
                    modifier = Modifier.padding(end = 8.dp).semantics(mergeDescendants = true) {}.then(handleModifier),
                    contentDescription = stringResource(Res.string.backing_reorder_sections),
                )
            }
        },
        pencil = {
            AnimatedVisibility(visible = onEdit != null, enter = fadeIn(), exit = fadeOut()) {
                EditPencil(label = textResource(Res.string.backing_section_edit, title), onClick = { onEdit?.invoke() })
            }
        },
        // On the pencil's own line rather than after the head's widest line (a note, the style, the timing), so that
        // nothing but a chip's gap stands between the two.
        afterPencil = if (hasControls && !isNarrow) {
            { SectionHeadControls(place = place, isHidden = isHidden, isOnOwnLine = false) }
        } else {
            null
        },
    )
}

/**
 * The name and the times it plays in a raised pill, as song details heads a section, filled as far as the section has
 * played ([progress]), then under it the [controls] where they have a line of their own, the [notes] (the names of
 * parts in them links to the parts, [HeadNoteText]) or an action in their place ([noteAction], crossfading into them),
 * the style, and the [timing] (a tempo and a time signature of its
 * own), read as one heading. It is no button: in a section's head its long
 * press lifts the section (the caller's [modifier]), and the [pencil] right after the pill, a button of its own, opens
 * the sheet, [afterPencil] following it on the head's top line, which the [handle] leads. The lines under that one start
 * at the head's edge, under the handle rather than the pill, on the keyline the bars and the lyrics start on. A row that is a button itself merges it instead ([isMerged] false), a merged node inside a button being read apart.
 */
@Composable
private fun SectionName(
    modifier: Modifier,
    title: String,
    passes: Int?,
    styleName: String?,
    litPass: Int?,
    isLit: Boolean,
    isHidden: Boolean = false,
    notes: List<HeadNote> = emptyList(),
    noteAction: (@Composable () -> Unit)? = null,
    timing: String? = null,
    progress: State<Float?>? = null,
    isMerged: Boolean = true,
    controls: (@Composable () -> Unit)? = null,
    handle: (@Composable () -> Unit)? = null,
    pencil: (@Composable () -> Unit)? = null,
    afterPencil: (@Composable () -> Unit)? = null,
) = Column(
    modifier = modifier.then(if (isMerged) Modifier.semantics(mergeDescendants = true) {} else Modifier),
) {
    // The pill is centred on the head's top line, where the handle and the pencil are, whatever lines follow it.
    Row(modifier = Modifier.heightIn(min = SECTION_HEAD_HEIGHT), verticalAlignment = Alignment.CenterVertically) {
        if (handle != null) Box(modifier = Modifier.align(Alignment.Top)) { handle() }
        Surface(
            // The pill gives way to the pencil, so that a long name wraps inside it rather than pushing the pencil out.
            modifier = Modifier.weight(1f, fill = false),
            shape = MaterialTheme.shapes.large,
            color = sectionContainerColor,
            shadowElevation = HEADER_ELEVATION,
        ) {
            Row(
                modifier = Modifier.sectionPlayProgress(progress).padding(horizontal = HEADER_HORIZONTAL_PADDING, vertical = HEADER_VERTICAL_PADDING),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionPillContent(title = title, passes = passes, litPass = litPass, isLit = isLit, isHidden = isHidden)
            }
        }
        // The pencil stays on the head's top line, level with the handle, under a name that wraps.
        if (pencil != null) {
            Box(modifier = Modifier.align(Alignment.Top).heightIn(min = SECTION_HEAD_HEIGHT), contentAlignment = Alignment.Center) { pencil() }
        }
        if (afterPencil != null) Box(modifier = Modifier.align(Alignment.Top)) { afterPencil() }
    }
    controls?.invoke()
    AnimatedContent(
        targetState = HeadNotes(notes, noteAction),
        contentKey = { it.action != null },
        transitionSpec = { fadeIn() togetherWith fadeOut() },
    ) { shown ->
        Column {
            shown.action?.let { Box(modifier = Modifier.padding(top = 4.dp)) { it() } }
            shown.notes.forEach { HeadNoteText(note = it) }
        }
    }
    FoldingLine(text = styleName)
    FoldingLine(text = timing)
}

/**
 * What a section's pill holds: the eye crossed out of a hidden one, its name, and the times it plays, lit while heard.
 */
@Composable
private fun RowScope.SectionPillContent(
    title: String,
    passes: Int?,
    litPass: Int?,
    isLit: Boolean,
    isHidden: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isLit) colors.primary else colors.onSurface, MaterialTheme.motionScheme.defaultEffectsSpec())
    val timesPlayed = stringResource(Res.string.backing_section_times)
    if (isHidden) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_visibility_off),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
    Text(
        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
        text = title,
        style = nameStyle(title, MaterialTheme.typography.titleSmall),
        color = color,
    )
    if (passes != null && passes > 1) {
        Text(
            modifier = Modifier.semantics {
                contentDescription = timesPlayed
                stateDescription = passes.toString()
            },
            text = if (litPass != null) {
                stringResource(Res.string.backing_section_pass, litPass, passes)
            } else {
                stringResource(Res.string.backing_section_passes, passes)
            }.isolatedLeftToRight(),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

/** A line of a head under its name, folding in and out with [text], which it keeps while it folds away. */
@Composable
private fun FoldingLine(text: String?) {
    val shown = remember { ShownLine() }
    if (text != null) shown.text = text
    AnimatedVisibility(
        visible = text != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        val line = shown.text
        Text(
            text = line,
            style = nameStyle(line, MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The text a head's line last showed. */
private class ShownLine {
    var text = ""
}

/** The height of the head's top line: a touch target's, as the handle's is. */
internal val SECTION_HEAD_HEIGHT = 48.dp

/** How far a section's card reaches past the section on either side, within the page's margin ([DraggedSection]). */
internal val SECTION_CARD_OUTSET = 8.dp

/** How long a section takes to lift off the lane, and to settle back onto it. */
private const val LIFT_DURATION_MILLIS = 450

/** What stands under a head's pill: its [notes], or an [action] in their place. */
private class HeadNotes(val notes: List<HeadNote>, val action: (@Composable () -> Unit)?)
