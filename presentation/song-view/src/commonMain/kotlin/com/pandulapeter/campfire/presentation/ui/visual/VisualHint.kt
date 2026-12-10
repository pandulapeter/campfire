/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf

/**
 * The hint over the Visual pane's song on how it is edited ([VisualHintCard]): shown ([isShown]) until dismissed
 * ([onDismissed]), which the editor remembers once per device, and never in read only mode.
 */
@Immutable
class VisualHint(val isShown: Boolean, val onDismissed: () -> Unit)

/** The editor's [VisualHint]; none where the song is drawn elsewhere. */
val LocalVisualHint = compositionLocalOf<VisualHint?> { null }
