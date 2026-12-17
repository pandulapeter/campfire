/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.ui.platform.Clipboard

/**
 * Puts [text] on the clipboard, answering whether it is there. Compose's own `setClipEntry` says nothing when the
 * desktop's clipboard is busy (another application writing it, often on Windows) or a browser refuses the write, and a
 * "copied" said then would be false.
 */
expect suspend fun Clipboard.copyText(text: String): Boolean

/**
 * Whether the platform says by itself that something was copied: Android from 13 on shows what it holds, and a
 * snackbar saying it again would only cover it.
 */
expect val isCopyConfirmedBySystem: Boolean
