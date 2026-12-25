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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * An alert dialog's text, with [content] under it. Scrolling, since the dialog clips its text slot: a long sentence at the
 * largest text size on a small phone, the Disconnect confirmation's four in German above all, would otherwise hide its end
 * and what is under it.
 */
@Composable
fun DialogText(
    text: String,
    content: @Composable ColumnScope.() -> Unit = {},
) = Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
    WholeWordText(text = text)
    content()
}
