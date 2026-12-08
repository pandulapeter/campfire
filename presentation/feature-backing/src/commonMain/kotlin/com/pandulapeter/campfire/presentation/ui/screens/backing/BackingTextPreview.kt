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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.bounceHorizontalScroll
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.theme.LocalMonospaceFontFamily

/**
 * [text], the ChordPro a tab writes, read only: selectable, so it can be copied into a song, and set in the editor's
 * monospace face. Never wrapped, since a style's steps line up in one column, so a long line scrolls sideways; laid out
 * from the left in every language, as the file is.
 */
@Composable
internal fun BackingTextPreview(
    modifier: Modifier = Modifier,
    text: String,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    val verticalScrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()
    Box(modifier = modifier.fadingTopEdge(verticalScrollState).bounceVerticalScroll(verticalScrollState)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            SelectionContainer(modifier = Modifier.fillMaxWidth().bounceHorizontalScroll(horizontalScrollState)) {
                Text(
                    modifier = Modifier.padding(
                        start = contentPadding.calculateLeftPadding(layoutDirection) + 16.dp,
                        end = contentPadding.calculateRightPadding(layoutDirection) + 16.dp,
                        top = 16.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp,
                    ),
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = LocalMonospaceFontFamily.current, textDirection = TextDirection.Ltr),
                    softWrap = false,
                )
            }
        }
    }
}
