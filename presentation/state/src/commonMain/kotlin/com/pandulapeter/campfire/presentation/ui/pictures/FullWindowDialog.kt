/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import androidx.compose.runtime.Composable

/**
 * A dialog whose [content] is given the whole window, under the status bar, the notch, and the navigation bar too, where a
 * dialog of its own accord keeps between them: the content keeps its controls clear of them by its insets.
 */
@Composable
internal expect fun FullWindowDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit)
