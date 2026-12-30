/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.sheet

import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import com.pandulapeter.campfire.presentation.ui.components.breaksWordIn
import com.pandulapeter.campfire.presentation.ui.components.canEndLineAfter
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import com.pandulapeter.campfire.presentation.ui.components.readAs
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import com.pandulapeter.campfire.presentation.ui.dialogs.songLabel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_edit
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.ignoresPresses
import org.jetbrains.compose.resources.painterResource

/**
 * The top of every sheet: what it is about, and a close button. A sheet whose list grows past the screen covers the
 * whole of it once it is dragged up, and a sheet that fills the screen has no scrim left to tap and no edge that looks
 * like it could be dragged back down, so the button is on the short sheets too, where the next one opened may not be
 * short. A sheet about one song or one setlist names it in the subtitle ([songLabel], or the setlist's title), even
 * where the screen behind it is that very song: it is opened from rows of other lists as readily as from the thing
 * itself, and one that named what its boxes are about only some of the time would read as two different sheets. A sheet
 * that cannot be dismissed ([onClose] null) has no close button, only its actions. Icon buttons side by side among the
 * [actions] reach into each other as a screen's bar's do (`Modifier.overlappingAction`, the later into the one before). They
 * take no press once the sheet is closing or its form is being written ([LocalIsSheetClosing]).
 *
 * Where the title does not fit between the buttons even at its smallest size, it goes under them with the subtitle, at the
 * sheet's whole width: cut to a few letters it would not say what the sheet does. That comes from the text size, the
 * language, and the window alone, so nothing done in the sheet may change the width of its [actions].
 */
@Composable
internal fun SheetHeader(
    title: String,
    subtitle: String,
    titleMaxLines: Int,
    titleEdit: TitleEdit?,
    actions: (@Composable RowScope.(close: () -> Unit) -> Unit)?,
    onClose: (() -> Unit)?,
    onActionDone: () -> Unit,
) {
    val typography = MaterialTheme.typography
    val measurer = rememberTextMeasurer()
    val smallestTitleStyle = nameStyle(title, typography.titleMedium).copy(fontSize = MIN_TITLE_FONT_SIZE)
    val titleLines = titleLinesOf(title, titleMaxLines)
    Layout(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        contents = listOf<@Composable () -> Unit>(
            {
                if (onClose != null) {
                    CampfireIconButton(
                        icon = painterResource(Res.drawable.ic_clear),
                        label = stringResource(Res.string.close),
                        onClick = onClose,
                    )
                }
            },
            { SheetNames(title = title, subtitle = subtitle, titleLines = titleLines, wrapsFirst = titleMaxLines > 1, titleEdit = titleEdit) },
            {
                if (actions != null) {
                    // Header actions need the same readable size as the title while retaining button label weight and spacing.
                    val actionTypography = remember(typography) {
                        typography.copy(labelLarge = typography.labelLarge.copy(fontSize = 16.sp, lineHeight = 24.sp))
                    }
                    MaterialTheme(typography = actionTypography) {
                        Row(
                            modifier = Modifier.ignoresPresses(LocalIsSheetClosing.current),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { actions(onActionDone) }
                    }
                }
            },
        ),
    ) { (closeMeasurables, namesMeasurables, actionsMeasurables), constraints ->
        // An action at the end sits as far from the edge as the close button does from the start.
        val edge = 4.dp.roundToPx()
        val textEdge = 16.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val close = closeMeasurables.firstOrNull()?.measure(loose)
        val start = if (close == null) textEdge else edge + close.width
        val action = actionsMeasurables.firstOrNull()?.measure(loose.copy(maxWidth = (constraints.maxWidth - start - edge).coerceAtLeast(0)))
        val end = if (action == null) textEdge else edge + action.width
        val roomBeside = (constraints.maxWidth - start - end).coerceAtLeast(0)
        val isBeside = action == null || run {
            val titleConstraints = Constraints(maxWidth = (roomBeside - if (titleEdit == null) 0 else TITLE_EDIT_ROOM.roundToPx()).coerceAtLeast(0))
            val layout = measurer.measure(text = title, style = smallestTitleStyle, maxLines = titleLines, constraints = titleConstraints)
            !layout.didOverflowWidth && !layout.multiParagraph.didExceedMaxLines && !layout.breaksWordIn(titleConstraints)
        }
        val namesWidth = if (isBeside) roomBeside else (constraints.maxWidth - textEdge * 2).coerceAtLeast(0)
        val names = namesMeasurables.first().measure(loose.copy(minWidth = namesWidth, maxWidth = namesWidth))
        val buttonsHeight = maxOf(close?.height ?: 0, action?.height ?: 0)
        val rowHeight = if (isBeside) maxOf(buttonsHeight, names.height) else buttonsHeight
        layout(constraints.maxWidth, if (isBeside) rowHeight else rowHeight + names.height) {
            close?.placeRelative(edge, Alignment.CenterVertically.align(close.height, rowHeight))
            names.placeRelative(if (isBeside) start else textEdge, if (isBeside) Alignment.CenterVertically.align(names.height, rowHeight) else rowHeight)
            action?.placeRelative(constraints.maxWidth - edge - action.width, Alignment.CenterVertically.align(action.height, rowHeight))
        }
    }
}

/** The title and under it the subtitle, the title a button where it can be edited. */
@Composable
private fun SheetNames(
    title: String,
    subtitle: String,
    titleLines: Int,
    wrapsFirst: Boolean,
    titleEdit: TitleEdit?,
) = Column {
    if (titleEdit == null) {
        SheetTitle(title = title, lines = titleLines, wrapsFirst = wrapsFirst)
    } else {
        CampfireTooltip(label = titleEdit.label) {
            Row(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClickLabel = titleEdit.label, role = Role.Button, onClick = titleEdit.onClick)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SheetTitle(modifier = Modifier.weight(1f, fill = false), title = title, lines = titleLines, wrapsFirst = wrapsFirst)
                Icon(
                    modifier = Modifier.padding(start = TITLE_EDIT_ROOM - TITLE_EDIT_ICON_SIZE).size(TITLE_EDIT_ICON_SIZE).readAs(titleEdit.label),
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (subtitle.isNotBlank()) {
        Text(
            text = subtitle,
            style = nameStyle(subtitle, MaterialTheme.typography.bodyMedium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SheetTitle(modifier: Modifier = Modifier, title: String, lines: Int, wrapsFirst: Boolean) = Text(
    modifier = modifier.semantics { heading() },
    text = title,
    style = nameStyle(title, MaterialTheme.typography.titleMedium),
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
    // Many languages name a sheet at greater length than a phone has room for between its buttons, and a large text size
    // does it in every language.
    autoSize = ShrinkToFit(minFontSize = MIN_TITLE_FONT_SIZE, maxFontSize = MaterialTheme.typography.titleMedium.fontSize, wrapsFirst = wrapsFirst),
)

/** How many lines [title] may take: [titleMaxLines], or two where that is one and the title can wrap at all ([canWrap]). */
private fun titleLinesOf(title: String, titleMaxLines: Int) = if (canWrap(title)) maxOf(titleMaxLines, 2) else 1

/**
 * Whether a line of [title] can end anywhere but between two letters of a word: at a blank or a dash, or in a script written
 * without blanks. A title that is one word, wider than its room at the smallest size, would otherwise be broken inside it,
 * which reads worse than an ellipsis at its end.
 */
internal fun canWrap(title: String) = title.trim().any(::canEndLineAfter)

private val MIN_TITLE_FONT_SIZE = 12.sp

/** What the mark after a title that can be edited takes, its gap included. */
private val TITLE_EDIT_ROOM = 24.dp
private val TITLE_EDIT_ICON_SIZE = 18.dp
