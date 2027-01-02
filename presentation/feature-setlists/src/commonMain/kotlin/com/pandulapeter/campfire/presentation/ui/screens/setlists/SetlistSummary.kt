/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.setlists

import androidx.compose.material3.Text
import com.pandulapeter.campfire.presentation.ui.components.SearchableText
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.setlists_pick_date
import com.pandulapeter.campfire.presentation.ui.components.SHORT_WINDOW_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.list.FastScrollerColumn
import com.pandulapeter.campfire.presentation.ui.components.list.asWideAsBesideFastScroller
import com.pandulapeter.campfire.presentation.ui.components.list.rememberHasLoadedLibrary
import com.pandulapeter.campfire.presentation.ui.components.labels.IconLabel
import com.pandulapeter.campfire.presentation.ui.components.labels.IconLabelMark
import com.pandulapeter.campfire.presentation.ui.components.list.SectionHeaderTouchArea
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.sizeIn
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_VERTICAL_PADDING
import com.pandulapeter.campfire.presentation.ui.components.songCard.SONG_CARD_TEXT_KEYLINE
import com.pandulapeter.campfire.presentation.ui.share.followedStatusText

/**
 * What there is to read about a setlist under the row naming it: its countdown and running time, then its description. Not a
 * second line of the header, so that every header's name stands at one height whatever the setlist says about itself.
 *
 * @param isAnimated Whether what arrives or leaves is animated, which it is not while the library is read ([rememberHasLoadedLibrary]):
 *   a summary growing after the list has its place would take the list off the end it was brought back to.
 * @param status How a followed setlist's link is doing ([followedStatusText]), above everything else; null for the library's.
 * @param countdown How far the setlist's day is, where the user asked for it ([countdownText]).
 * @param onCountdownClick Opens the calendar of the setlist's date; null where it cannot be changed (read only mode, an
 *   archived setlist).
 * @param descriptionAlpha The description's fade as the setlist folds away or opens, read while drawn.
 * @param runningTime How long the setlist takes ([runningTimeText]), after the countdown.
 * @param setTimes How long each of its sets does ([setTimesText]), after that.
 * @param scrollerColumn The list's, whose room the summary leaves whether or not it is there ([asWideAsBesideFastScroller]).
 * @param onClick What a click on the summary does, the header's own click, its press drawn by the header over both
 *   through their shared [interactionSource]; null where the summary takes no click. The countdown takes its own, the description
 *   only while a tap opens it or closes it, and screen readers and the keyboard find the click on the header alone.
 * @param pressOrigin Where the summary is from its header, which is where a press on it starts in the header's ripple.
 * @param onContextClick Opens the header's menu on a right click anywhere on the summary; null where there is none.
 */
@Composable
internal fun SetlistSummary(
    modifier: Modifier = Modifier,
    isAnimated: Boolean,
    status: String?,
    countdown: String?,
    onCountdownClick: (() -> Unit)?,
    runningTime: String?,
    setTimes: String?,
    description: String,
    descriptionAlpha: () -> Float,
    contentPadding: PaddingValues,
    scrollerColumn: FastScrollerColumn,
    onClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource,
    pressOrigin: () -> Offset,
    onContextClick: (() -> Unit)?,
) = Box(
    modifier = modifier.onContextClick(onContextClick),
) {
    if (onClick != null) {
        SectionHeaderTouchArea(
            modifier = Modifier.matchParentSize(),
            interactionSource = interactionSource,
            isPressDrawn = false,
            pressOrigin = pressOrigin,
            onClick = onClick,
        )
    }
    // A description of four lines is most of what a short window shows, and with the keyboard
    // of a search up it pushes the setlist's songs out of sight, so there it starts at two
    // lines and opens on a tap. The keyboard counts, since that is when the room runs out.
    var isDescriptionExpanded by rememberSaveable { mutableStateOf(false) }
    // Derived, so that the keyboard sliding recomposes the item only as it crosses the threshold.
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val isCompactHeight by remember(windowInfo, density, contentPadding) {
        derivedStateOf { windowInfo.sizeIn(density).height - contentPadding.calculateBottomPadding() < SHORT_WINDOW_HEIGHT }
    }
    // Whether the description is cut short, which is when a tap on it has something to open.
    var isDescriptionCut by remember { mutableStateOf(false) }
    // The outset leaves the countdown's pressed highlight the room above it that animateContentSize would clip away,
    // without moving anything in the list.
    Column(
        modifier = Modifier
            .outset(vertical = LABEL_TOUCH_VERTICAL_PADDING)
            .asWideAsBesideFastScroller(scrollerColumn)
            .then(if (isAnimated) Modifier.animateContentSize() else Modifier)
            .padding(
                start = SONG_CARD_TEXT_KEYLINE,
                top = LABEL_TOUCH_VERTICAL_PADDING,
                end = SONG_CARD_TEXT_KEYLINE,
                // The header's press ends a card's padding above the item's end ([SectionHeaderTouchArea]), and the summary
                // ends as far above that as the press does above the first card, which is how far apart two cards are.
                bottom = SONG_CARD_VERTICAL_PADDING * 3 + LABEL_TOUCH_VERTICAL_PADDING,
            ),
    ) {
        if (status != null) {
            Text(
                modifier = Modifier.graphicsLayer { alpha = descriptionAlpha() }.padding(bottom = SUMMARY_LINE_GAP),
                text = status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // A row too narrow for both puts the running time under the countdown rather than cutting it short. It does not
        // travel there: it is moved by the countdown's own coming and going, and trailing that would draw it over it.
        FlowRow {
            val hasDescription = description.isNotBlank()
            SummaryLabel(isAnimated = isAnimated, text = countdown, mark = IconLabelMark.DATE, hasDescription = hasDescription, onClick = onCountdownClick)
            SummaryLabel(isAnimated = isAnimated, text = runningTime, mark = IconLabelMark.DURATION, hasDescription = hasDescription, onClick = null)
            SummaryLabel(isAnimated = isAnimated, text = setTimes, mark = IconLabelMark.DURATION, hasDescription = hasDescription, onClick = null)
        }
        if (description.isNotBlank()) {
            SearchableText(
                // Capped where a wide window would otherwise run a line across every column of cards, too long to read.
                modifier = Modifier
                    .graphicsLayer { alpha = descriptionAlpha() }
                    .widthIn(max = DESCRIPTION_MAX_WIDTH)
                    // No click of its own unless it has one to take, a disabled one included: it would keep the
                    // touch from the summary's behind it.
                    .then(
                        if (isCompactHeight && (isDescriptionCut || isDescriptionExpanded)) {
                            Modifier.clip(MaterialTheme.shapes.small).clickable { isDescriptionExpanded = !isDescriptionExpanded }
                        } else {
                            Modifier
                        },
                    ),
                onTextLayout = { isDescriptionCut = it.hasVisualOverflow },
                maxLines = if (isCompactHeight && !isDescriptionExpanded) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                text = description,
                style = nameStyle(description, MaterialTheme.typography.bodyMedium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * One fact about the setlist, the countdown or the running time, which comes and goes with what it is made of. One that
 * does something on a tap lights up in a pill around it, laid out in its own size so that it stands where a label that
 * does nothing would.
 */
@Composable
private fun SummaryLabel(isAnimated: Boolean, text: String?, mark: IconLabelMark, hasDescription: Boolean, onClick: (() -> Unit)?) {
    // Kept through its exit animation, which would otherwise run on an empty label.
    var lastText by remember { mutableStateOf(text.orEmpty()) }
    text?.let { lastText = it }
    // The pill's room is inside the AnimatedVisibility, whose expansion clips to its bounds, and taken back outside it.
    AnimatedVisibility(
        modifier = Modifier.outset(horizontal = LABEL_TOUCH_HORIZONTAL_PADDING, vertical = LABEL_TOUCH_VERTICAL_PADDING),
        visible = text != null,
        enter = if (isAnimated) fadeIn() + expandHorizontally() else EnterTransition.None,
        exit = if (isAnimated) fadeOut() + shrinkHorizontally() else ExitTransition.None,
    ) {
        // The room around it is its own rather than the column's or the row's spacing, which would also separate the
        // description from a label that is not there and push it away from the header.
        IconLabel(
            modifier = Modifier
                .padding(end = SUMMARY_LABEL_GAP, bottom = if (hasDescription) SUMMARY_LINE_GAP else 0.dp)
                .clip(CircleShape)
                .then(if (onClick == null) Modifier else Modifier.clickable(onClickLabel = stringResource(Res.string.setlists_pick_date), onClick = onClick))
                .padding(horizontal = LABEL_TOUCH_HORIZONTAL_PADDING, vertical = LABEL_TOUCH_VERTICAL_PADDING),
            text = lastText,
            mark = mark,
            style = MaterialTheme.typography.bodyMedium,
            // A time cut short would be another time.
            autoSize = MaterialTheme.typography.bodyMedium.fontSize.shrinkToFit(),
        )
    }
}

/**
 * Draws the content [horizontal] and [vertical] past every edge of the room it is laid out in, which is the room the
 * content would take without them.
 */
private fun Modifier.outset(horizontal: Dp = 0.dp, vertical: Dp) = layout { measurable, constraints ->
    val horizontalOutset = horizontal.roundToPx()
    val verticalOutset = vertical.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = horizontalOutset * 2, vertical = verticalOutset * 2))
    layout(placeable.width - horizontalOutset * 2, placeable.height - verticalOutset * 2) {
        placeable.placeRelative(-horizontalOutset, -verticalOutset)
    }
}

/** The room between the labels and the description under them. */
private val SUMMARY_LINE_GAP = 8.dp

/** The widest a description is set, about the length of a line a book would set it in at this size. */
private val DESCRIPTION_MAX_WIDTH = 720.dp

/** The room between a label and the one after it. */
private val SUMMARY_LABEL_GAP = 12.dp

/** The room around a label for its pressed highlight, beside its text. */
private val LABEL_TOUCH_HORIZONTAL_PADDING = 8.dp

/** The room around a label for its pressed highlight, above and below its text. */
private val LABEL_TOUCH_VERTICAL_PADDING = 4.dp
