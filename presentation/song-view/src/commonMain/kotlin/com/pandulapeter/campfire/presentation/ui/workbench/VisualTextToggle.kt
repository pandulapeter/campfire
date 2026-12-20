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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.controls.segmentShape
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Visual or Text, one choice for the whole page of the song editor: the song drawn and edited in place, or the ChordPro
 * file it is, typed into. Visual comes first, as the side it opens on until a pick. Each segment is its name alone where the room the
 * choice is given holds both names whole ([viewToggleSegmentWidth], measured, never a breakpoint), else its icon alone,
 * named by its tooltip: at 360 dp the controls beside it leave too little for "Visual" in most of the app's languages
 * ("Візуально", "Wizualnie", "Vizuálně"), a name cut short would leave the choice unreadable, and a line of its own
 * would take a pinned row's height from the page. The two forms grow into each other, the names fading in over the
 * icons as the segments widen, so a resized window, another language, or a neighbour coming or going moves nothing at
 * once.
 *
 * Measuring the names against the room makes it a `BoxWithConstraints`, which throws where a parent asks for its
 * intrinsic size; it is as wide as its segments, never stretched to the room.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VisualTextToggle(
    modifier: Modifier = Modifier,
    isTextShown: Boolean,
    onTextShownChanged: (Boolean) -> Unit,
) = BoxWithConstraints(modifier = modifier) {
    val options = listOf(
        Triple(false, stringResource(Res.string.backing_view_visual), Res.drawable.ic_backing),
        Triple(true, stringResource(Res.string.backing_view_text), Res.drawable.ic_attachment_document),
    )
    val density = LocalDensity.current
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val labels = options.map { it.second }
    // Compared by equality, so the names are measured again only for another language or density (the font scale).
    val labelWidths = remember(labels, labelStyle, density) {
        labels.map { with(density) { textMeasurer.measure(text = it, style = labelStyle, maxLines = 1).size.width.toDp() } }
    }
    val labeledWidth = viewToggleSegmentWidth(labelWidths = labelWidths, availableWidth = maxWidth)
    val isLabeled = labeledWidth != null
    val segmentWidth by animateDpAsState(
        targetValue = labeledWidth ?: VIEW_SEGMENT_WIDTH,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.width(segmentWidth * options.size)) {
        options.forEachIndexed { index, (value, label, icon) ->
            // The wrapper takes the segment's share of the row: Material's own weight on the button no longer reaches it.
            CampfireTooltip(modifier = Modifier.weight(1f), label = label, isEnabled = !isLabeled) {
                SegmentedButton(
                    modifier = Modifier.fillMaxWidth(),
                    selected = value == isTextShown,
                    onClick = { if (value != isTextShown) onTextShownChanged(value) },
                    shape = segmentShape(index = index, count = options.size),
                    icon = {},
                    contentPadding = PaddingValues(0.dp),
                    label = { ViewSegmentContent(label = label, icon = icon, isLabeled = isLabeled) },
                )
            }
        }
    }
}

/**
 * A segment's name where [isLabeled], else its icon, named to a screen reader; the one fades into the other as the segment's width changes.
 */
@Composable
private fun ViewSegmentContent(
    label: String,
    icon: DrawableResource,
    isLabeled: Boolean,
) {
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = isLabeled,
        transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
        contentAlignment = Alignment.Center,
    ) { isNamed ->
        if (isNamed) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        } else {
            Icon(painter = painterResource(icon), contentDescription = label)
        }
    }
}

/**
 * The width of each segment showing its name, where two segments of it (as wide as the longest name asks, since Material
 * makes every segment as wide as the widest) fit [availableWidth]; null where they do not, the segments then showing
 * their icons alone.
 */
internal fun viewToggleSegmentWidth(labelWidths: List<Dp>, availableWidth: Dp): Dp? {
    val widest = labelWidths.maxOrNull() ?: return null
    val segment = maxOf(widest + VIEW_LABELED_SEGMENT_CHROME, VIEW_SEGMENT_WIDTH)
    return segment.takeIf { it * labelWidths.size <= availableWidth }
}

/**
 * The width of one of the choice's segments showing its icon alone: at 360 dp the Backing screen's row (its start margin,
 * the pill, the gap, play, and the end inset: 16 + 156 + 8 + 48 + 8 dp) leaves 124 dp, less the 8 dp before the pill.
 */
private val VIEW_SEGMENT_WIDTH = 56.dp

/** What a segment showing its name holds besides the name: the padding Material gives a label at either side, and its border. */
private val VIEW_LABELED_SEGMENT_CHROME = 12.dp * 2 + 1.dp

/** The width of the whole choice showing its icons alone, the least it takes: what a row beside it leaves free for it. */
val VISUAL_TEXT_TOGGLE_MIN_WIDTH = VIEW_SEGMENT_WIDTH * 2
