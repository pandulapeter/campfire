/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.isStrongRtl
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf
import com.pandulapeter.campfire.presentation.localization.currentLanguage
import com.pandulapeter.campfire.presentation.localization.layoutDirection

/**
 * [style] for a [name] drawn by itself (a song's title, its artist, a setlist, a tag, a key, a chord), which is written in
 * its own letters' direction: in the interface's, an English title would have its closing "!" and a key its flat in front
 * of it in Hebrew, and a Hebrew title the same in English. The line still starts at the side the interface's lines start at.
 * The style comes back as it is for a name of the interface's own direction. A text put together of isolated parts
 * (`textResource`, `joinIsolated`) keeps the interface's order too, unless every letter in it is of the other direction:
 * only names then, which would be cut at their start rather than their end.
 */
@Composable
fun nameStyle(
    name: String,
    style: TextStyle = LocalTextStyle.current,
): TextStyle = style.inDirectionOf(name = name, layoutDirection = LocalLayoutDirection.current)

/**
 * This style for a sentence of the interface's shown where the layout follows a song: in the direction of the app's
 * language, which the song's would otherwise order it by, its closing period at the wrong end.
 */
fun TextStyle.inAppDirection() =
    copy(textDirection = if (currentLanguage.value.layoutDirection == LayoutDirection.Rtl) TextDirection.Rtl else TextDirection.Ltr)

internal fun TextStyle.inDirectionOf(name: String, layoutDirection: LayoutDirection): TextStyle {
    val isInterfaceRightToLeft = layoutDirection == LayoutDirection.Rtl
    val isRightToLeft = if (name.any { it in DIRECTION_ISOLATES }) {
        name.directionOfEveryLetter() ?: isInterfaceRightToLeft
    } else {
        writingDirectionOf(name) == WritingDirection.RIGHT_TO_LEFT
    }
    if (isRightToLeft == isInterfaceRightToLeft) return this
    return copy(
        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
        textAlign = when (textAlign) {
            TextAlign.Unspecified, TextAlign.Start -> if (isRightToLeft) TextAlign.Left else TextAlign.Right
            else -> textAlign
        },
    )
}

/** Whether every letter of [this] is written from the right (true) or from the left (false), null where both are or none is. */
private fun String.directionOfEveryLetter() = filter(Char::isLetter).map { isStrongRtl(it.code) }.distinct().singleOrNull()

private val DIRECTION_ISOLATES = '\u2066'..'\u2068'
