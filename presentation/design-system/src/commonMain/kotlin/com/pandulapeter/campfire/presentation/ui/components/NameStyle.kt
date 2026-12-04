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
import com.pandulapeter.campfire.chordpro.language.writingDirectionOf

/**
 * [style] for a [name] drawn by itself (a song's title, its artist, a setlist, a tag, a key, a chord), which is written in
 * its own letters' direction: in the interface's, an English title would have its closing "!" and a key its flat in front
 * of it in Hebrew, and a Hebrew title the same in English. The line still starts at the side the interface's lines start at.
 * The style comes back as it is for a name of the interface's own direction, and for a text put together of isolated
 * parts (`textResource`, `joinIsolated`), whose order is the interface's.
 */
@Composable
fun nameStyle(
    name: String,
    style: TextStyle = LocalTextStyle.current,
): TextStyle = style.inDirectionOf(name = name, layoutDirection = LocalLayoutDirection.current)

internal fun TextStyle.inDirectionOf(name: String, layoutDirection: LayoutDirection): TextStyle {
    val isRightToLeft = writingDirectionOf(name) == WritingDirection.RIGHT_TO_LEFT
    if (isRightToLeft == (layoutDirection == LayoutDirection.Rtl) || name.any { it in DIRECTION_ISOLATES }) return this
    return copy(
        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
        textAlign = when (textAlign) {
            TextAlign.Unspecified, TextAlign.Start -> if (isRightToLeft) TextAlign.Left else TextAlign.Right
            else -> textAlign
        },
    )
}

private val DIRECTION_ISOLATES = '⁦'..'⁨'
