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

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/**
 * What a [SuggestionCard] says and its presses: what the edit would do ([text]) and the one press that does it or opens
 * its sheet ([action], [onAction]), beside it while the text stands there on one line, or on as many as are no taller than
 * the button, else under it: a sentence beside a button as long as itself would wrap to a word or two a line on a phone.
 * Then the press that puts the offer away, where it can be ([dismiss], [onDismiss]): a worded button, since an icon in a
 * corner says nothing of what closing it means.
 * The sentence and the buttons' labels stand on one keyline, [textInset] from either edge: the buttons reach
 * [BUTTON_LABEL_INSET] past what they draw, so their row starts that much nearer the edge, and beside the sentence that is
 * the gap between the two. The sentence is padded to a
 * button's height, so it is centered beside one and stands as far from the card's top as a label does from its bottom; a
 * smaller [textPadding] lets two lines of it stand beside the button, for a card that has to be low.
 *
 * A layout of its own rather than a flow row, whose intrinsic height is not always the height it takes: the song's columns
 * are filled by the one, and end past the window's room by the difference.
 */
@Composable
fun SuggestionContent(
    modifier: Modifier,
    text: String,
    textColor: Color,
    action: String,
    onAction: () -> Unit,
    dismiss: String? = null,
    onDismiss: () -> Unit = {},
    textInset: Dp = SUGGESTION_TEXT_INSET,
    textPadding: Dp = 10.dp,
) = Layout(
    modifier = modifier,
    content = {
        Text(
            modifier = Modifier.padding(start = textInset, top = textPadding, bottom = textPadding),
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = textColor,
        )
        TextButton(onClick = onAction) {
            Text(action)
        }
        if (dismiss != null) {
            TextButton(onClick = onDismiss) {
                Text(dismiss)
            }
        }
    },
) { measurables, constraints ->
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val inset = (textInset - BUTTON_LABEL_INSET).roundToPx()
    val buttons = measurables.drop(1).map { it.measure(loose.offset(horizontal = -2 * inset)) }
    // The widths asked for, never the measured ones: an intrinsic height is answered with children as wide as the card.
    val buttonsWidth = measurables.drop(1).sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + 2 * inset
    val sentence = measurables.first()
    val roomBeside = if (constraints.hasBoundedWidth) constraints.maxWidth - buttonsWidth else Constraints.Infinity
    // Of one row where they fit beside the words, of one under them, or a row each where even two do not fit.
    val isOneRow = buttonsWidth <= constraints.maxWidth
    val rowHeight = buttons.maxOf { it.height }
    val isBeside = sentence.maxIntrinsicWidth(Constraints.Infinity) <= roomBeside ||
        // Never narrower than its longest word, which would be broken.
        sentence.minIntrinsicWidth(Constraints.Infinity) <= roomBeside && sentence.minIntrinsicHeight(roomBeside) <= rowHeight
    val words = sentence.measure(if (isBeside) loose.copy(maxWidth = roomBeside) else loose.offset(horizontal = -textInset.roundToPx()))
    val buttonsHeight = if (isOneRow) rowHeight else buttons.sumOf { it.height }
    val width = (if (isBeside) words.width + buttonsWidth else maxOf(words.width, buttonsWidth)).coerceIn(constraints.minWidth, constraints.maxWidth)
    val height = if (isBeside) maxOf(words.height, rowHeight) else words.height + buttonsHeight
    layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
        words.placeRelative(x = 0, y = if (isBeside) (height - words.height) / 2 else 0)
        var x = if (isBeside) width - buttonsWidth + inset else inset
        var y = if (isBeside) (height - rowHeight) / 2 else words.height
        buttons.forEach { button ->
            button.placeRelative(x, y)
            if (isOneRow) x += button.width else y += button.height
        }
    }
}

internal val SUGGESTION_MAX_WIDTH = 640.dp

/** How far from a suggestion's edge its words stand where nothing asks for another keyline. */
val SUGGESTION_TEXT_INSET = 16.dp

/** How far inside its own bounds a text button's label is drawn. */
private val BUTTON_LABEL_INSET = 12.dp
