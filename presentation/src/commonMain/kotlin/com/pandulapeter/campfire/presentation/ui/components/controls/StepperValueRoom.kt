/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.scaled

/**
 * How a [Stepper]'s value is written: in the weight of the labels and pills around it, the instrument pill's and the
 * section headers' among them, so that none of them reads as a different kind of control; a changed value is set apart
 * by its color. Its digits are tabular, every one as wide as the others, so that a number is as wide as any other with
 * as many digits and the ends of a range are the widest values of it (see [StepperValueRoom]).
 */
@Composable
internal fun stepperValueStyle(fontScale: Float) = MaterialTheme.typography.labelLarge.scaled(fontScale).copy(
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
)

/**
 * Takes the room of the widest of [values] and [StepperResetMark] after it in the box it is put in, measured and never
 * drawn or read aloud: the widest values a stepper can show, so that its pill keeps one length whatever it shows and
 * whether it can be reset, and the buttons stay under the finger.
 *
 * @param isResettable Whether the room of a reset icon is kept too.
 * @param isResetPressable Whether that icon takes a press of its own, which makes it wider (see [stepperResetMarkWidth]).
 */
@Composable
internal fun StepperValueRoom(
    modifier: Modifier = Modifier,
    values: List<String>,
    style: TextStyle,
    isResettable: Boolean,
    isResetPressable: Boolean,
    fontScale: Float,
) = Row(
    modifier = modifier
        .clearAndSetSemantics {}
        .drawWithContent {},
) {
    Box {
        values.forEach { value ->
            Text(
                text = value,
                style = style,
                softWrap = false,
            )
        }
    }
    if (isResettable) Spacer(Modifier.width(stepperResetMarkWidth(fontScale = fontScale, isPressable = isResetPressable)))
}

/**
 * How wide [StepperValueRoom] lays itself out for the same arguments, measured as text before anything is drawn, for a
 * caller that decides a layout by a stepper's width. Kept beside it so that the two cannot drift apart unnoticed.
 */
@Composable
internal fun stepperValueRoomWidth(
    values: List<String>,
    style: TextStyle,
    isResettable: Boolean,
    isResetPressable: Boolean,
    fontScale: Float,
): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(measurer, values, style, density) {
        with(density) { values.maxOfOrNull { measurer.measure(text = it, style = style, softWrap = false).size.width.toDp() } ?: 0.dp }
    }
    return if (isResettable) widest + stepperResetMarkWidth(fontScale = fontScale, isPressable = isResetPressable) else widest
}
