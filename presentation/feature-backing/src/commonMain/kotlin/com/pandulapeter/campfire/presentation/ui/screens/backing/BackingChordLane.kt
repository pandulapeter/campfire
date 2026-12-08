/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.material3.Surface
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.pandulapeter.campfire.presentation.resources.backing_reorder_sections
import com.pandulapeter.campfire.presentation.ui.components.DragHandle
import sh.calvin.reorderable.ReorderableColumn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import com.pandulapeter.campfire.presentation.resources.backing_add_section
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_pass
import com.pandulapeter.campfire.presentation.resources.backing_section_passes
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * The chord lane under the step grid, a chart of the draft's sections: each its name (with the times it plays), which
 * opens its sheet, then its bars a row per written line as a chart prints them, wrapping where the width needs, the bar
 * being heard lit, and Add bar after its last; under them Add section. The key, over them, moves them all. A bar is as wide as its names need
 * ([laneBarLayoutOf]), so a name a transposition lengthens widens its bar rather than being cut, and draws the repeat
 * signs on its edges. A bar opens its sheet ([BackingBarSheet]). The bars run from the left in every language, as the
 * step grid's time does, the names, tooltips, and the title in the app's direction.
 */
@Composable
internal fun BackingChordLane(
    modifier: Modifier = Modifier,
    lane: ChordLane,
    key: String?,
    litBar: Int?,
    litPass: Int?,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: (section: Int) -> Unit,
    onSectionClicked: (Int) -> Unit,
    onSectionAdded: (label: String?) -> Unit,
    onSectionMoved: (section: Int, offset: Int) -> Unit,
    onKeyMoved: (semitones: Int) -> Unit,
) = Column(modifier = modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsSectionTitle(
            modifier = Modifier.weight(1f),
            text = stringResource(Res.string.chords),
            contentPadding = PaddingValues(),
        )
        // The key moves the chords below it, every section's, as the editor's stepper moves a file, never the style.
        TextTranspositionControls(
            key = key,
            isEnabled = true,
            widestValues = WIDEST_KEYS,
            onTransposed = onKeyMoved,
        )
    }
    val litSection = litBar?.let(lane::sectionOf)
    val hapticFeedback = LocalHapticFeedback.current
    val isReorderable = lane.sections.size > 1
    // A section is dragged by its handle or by a long press on its head; the move is written once it is dropped, so one
    // drag is one edit (and one step of Undo), the sections it passed each moving one place back.
    ReorderableColumn(
        list = lane.sections,
        onSettle = { from, to -> if (from != to) onSectionMoved(from, to - from) },
        onMove = { hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
    ) { index, section, isDragging ->
        ReorderableItem {
            DraggedSection(isDragging = isDragging) {
                val onDragStarted: (Offset) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val onDragStopped: (Float) -> Unit = { hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureEnd) }
                SectionHead(
                    modifier = Modifier.longPressDraggableHandle(enabled = isReorderable, onDragStarted = onDragStarted, onDragStopped = onDragStopped),
                    handleModifier = Modifier.draggableHandle(enabled = isReorderable, onDragStarted = onDragStarted, onDragStopped = onDragStopped),
                    title = sectionTitleOf(section, index),
                    passes = section.passes,
                    litPass = litPass.takeIf { litSection == index },
                    isLit = litSection == index,
                    isReorderable = isReorderable,
                    onClick = { onSectionClicked(index) },
                )
                SectionBars(
                    section = section,
                    firstBar = lane.firstBarOf(index),
                    litBar = litBar,
                    notation = notation,
                    onBarClicked = onBarClicked,
                    onBarAdded = { onBarAdded(index) },
                )
            }
        }
    }
    AddSectionButton(onSectionAdded = onSectionAdded)
}

/** A section, head and bars, lifted off the lane while it is dragged, as a setlist's row is. */
@Composable
private fun DraggedSection(
    isDragging: Boolean,
    content: @Composable () -> Unit,
) {
    val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp)
    val color by animateColorAsState(
        if (isDragging) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0f),
        MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = color,
        shadowElevation = elevation,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

/**
 * A section's name over its bars, the name opening its sheet: the times it plays beside it where it plays more than
 * once (the pass heard, while it plays), and a pencil saying it can be changed; at the row's end the handle it is dragged
 * by while there is another section. Lit while one of its bars is heard.
 */
@Composable
private fun SectionHead(
    modifier: Modifier,
    handleModifier: Modifier,
    title: String,
    passes: Int?,
    litPass: Int?,
    isLit: Boolean,
    isReorderable: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // The handle leads the head, as a setlist row's does at its edge, and its width comes and goes with it so the name
    // slides over rather than jumping when the last but one section is removed.
    AnimatedVisibility(
        visible = isReorderable,
        enter = fadeIn() + expandHorizontally(),
        exit = fadeOut() + shrinkHorizontally(),
    ) {
        DragHandle(modifier = handleModifier, contentDescription = stringResource(Res.string.backing_reorder_sections))
    }
    SectionName(
        modifier = modifier.weight(1f, fill = false),
        title = title,
        passes = passes,
        litPass = litPass,
        isLit = isLit,
        onClick = onClick,
    )
}

@Composable
private fun SectionName(
    modifier: Modifier,
    title: String,
    passes: Int?,
    litPass: Int?,
    isLit: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (isLit) colors.primary else colors.onSurface, MaterialTheme.motionScheme.defaultEffectsSpec())
    val timesPlayed = stringResource(Res.string.backing_section_times)
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = SECTION_HEAD_HEIGHT)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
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
                },
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
        }
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_edit),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }
}

/** A section's bars, a row per written line, wrapping, and Add bar after the last. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionBars(
    section: GridSection,
    firstBar: Int,
    litBar: Int?,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: () -> Unit,
) {
    val appDirection = LocalLayoutDirection.current
    BoxWithConstraints {
        val rowWidth = constraints.maxWidth.toFloat()
        val textStyle = MaterialTheme.typography.labelLarge
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val metrics = remember(density) {
            with(density) {
                LaneBarMetrics(
                    minBarWidth = LANE_BAR_MIN_WIDTH.toPx(),
                    minCellWidth = LANE_CELL_MIN_WIDTH.toPx(),
                    cellPadding = LANE_CELL_PADDING.toPx(),
                    barPadding = (LANE_BAR_PADDING + REPEAT_SIGN_ROOM).toPx(),
                )
            }
        }
        val rows = remember(section) { section.bars.withIndex().groupBy { it.value.line }.values.toList() }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEachIndexed { row, bars ->
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A bar added or removed, or a narrower window, moves the bars after it onto their places rather than jumping.
                        val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
                        bars.forEach { (indexInSection, bar) ->
                            val index = firstBar + indexInSection
                            val texts = laneBarTextsOf(bar, notation)
                            val layout = remember(texts, textStyle, rowWidth, metrics) {
                                val widths = texts.map { textMeasurer.measure(text = it, style = textStyle, softWrap = false, maxLines = 1).size.width.toFloat() }
                                laneBarLayoutOf(textWidths = widths, maxWidth = rowWidth, metrics = metrics)
                            }
                            LaneBar(
                                modifier = placement,
                                number = index + 1,
                                texts = texts,
                                layout = layout,
                                opensRepeat = bar.written.opening.opensRepeat,
                                closesRepeat = bar.written.closing.closesRepeat,
                                isLit = index == litBar,
                                onClick = { onBarClicked(index) },
                            )
                        }
                        if (row == rows.lastIndex) {
                            CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
                                CampfireIconButton(
                                    modifier = placement,
                                    icon = painterResource(Res.drawable.ic_add),
                                    label = stringResource(Res.string.backing_add_bar),
                                    onClick = onBarAdded,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Add section, a dropdown of the usual names and Other, which asks for one. */
@Composable
private fun AddSectionButton(onSectionAdded: (label: String?) -> Unit) {
    val names = sectionKindNames()
    var isNaming by remember { mutableStateOf(false) }
    if (isNaming) {
        SectionPickerSheet(
            title = stringResource(Res.string.backing_add_section),
            kind = null,
            name = "",
            isNameFocused = true,
            onPicked = { kind, name -> onSectionAdded(sectionLabelOf(kind, name, names)) },
            onDismiss = { isNaming = false },
        )
    }
    OverflowMenu(
        modifier = Modifier.padding(top = 16.dp),
        button = { open ->
            FilledTonalButton(onClick = open) {
                Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.backing_add_section))
            }
        },
    ) { select ->
        names.values.forEach { name ->
            CampfireMenuItem(text = { Text(name) }, onClick = { select { onSectionAdded(name) } })
        }
        CampfireMenuItem(text = { Text(stringResource(Res.string.backing_section_other_name)) }, onClick = { select { isNaming = true } })
    }
}

@Composable
private fun LaneBar(
    modifier: Modifier,
    number: Int,
    texts: List<String>,
    layout: LaneBarLayout,
    opensRepeat: Boolean,
    closesRepeat: Boolean,
    isLit: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(Res.string.backing_bar, number)
    val chords = texts.filter { it.isNotEmpty() && it != HOLD_MARK }.joinToString(" ")
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.let { it.copy(fontSize = it.fontSize * layout.textScale, lineHeight = it.lineHeight * layout.textScale) }
    Row(
        modifier = modifier
            .heightIn(min = LANE_BAR_HEIGHT)
            .background(color = if (isLit) colors.primary else colors.surfaceContainerHigh, shape = LANE_BAR_SHAPE)
            .repeatSigns(opens = opensRepeat, closes = closesRepeat, color = if (isLit) colors.onPrimary else colors.onSurfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = name
                stateDescription = chords
            }
            .padding(horizontal = LANE_BAR_PADDING + REPEAT_SIGN_ROOM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        texts.zip(layout.cellWidths).forEach { (text, width) ->
            Box(modifier = Modifier.width(with(density) { width.toDp() }), contentAlignment = Alignment.Center) {
                Text(
                    modifier = Modifier.clearAndSetSemantics {},
                    text = text,
                    style = style,
                    color = if (isLit) colors.onPrimary else colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = if (layout.isWrapping) Int.MAX_VALUE else 1,
                    softWrap = layout.isWrapping,
                    // Each cell is measured to hold its name whole, so nothing is ever ellipsized away.
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

/** Four plain bars to a row at 360 dp; a bar whose names need more is wider. */
private val LANE_BAR_MIN_WIDTH = 72.dp
private val LANE_BAR_HEIGHT = 48.dp
private val LANE_BAR_PADDING = 4.dp
private val LANE_CELL_MIN_WIDTH = 16.dp
private val LANE_CELL_PADDING = 2.dp
private val LANE_BAR_SHAPE = RoundedCornerShape(8.dp)

/** The room either end of a bar keeps for a repeat sign, so that every bar is laid out alike whether it has one or not. */
private val REPEAT_SIGN_ROOM = 6.dp
private val SECTION_HEAD_HEIGHT = 40.dp

/**
 * A repeat's start (a thick bar line, then two dots) drawn inside the bar's start where [opens], and its end, mirrored,
 * inside its end where [closes], as a chart prints them, so the passes of a section are seen where they are written.
 */
private fun Modifier.repeatSigns(opens: Boolean, closes: Boolean, color: Color) = if (!opens && !closes) {
    this
} else {
    drawWithContent {
        drawContent()
        val line = 2.5.dp.toPx()
        val lineX = 3.dp.toPx()
        val dotX = 7.5.dp.toPx()
        val radius = 1.5.dp.toPx()
        fun signAt(lineCenter: Float, dotCenter: Float) {
            drawLine(color, Offset(lineCenter, size.height * 0.3f), Offset(lineCenter, size.height * 0.7f), strokeWidth = line)
            drawCircle(color, radius, Offset(dotCenter, size.height * 0.42f))
            drawCircle(color, radius, Offset(dotCenter, size.height * 0.58f))
        }
        if (opens) signAt(lineX, dotX)
        if (closes) signAt(size.width - lineX, size.width - dotX)
    }
}

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
