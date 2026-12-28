/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.platformTypefacesLoader
import org.jetbrains.skia.paragraph.FontCollection

@OptIn(InternalComposeUiApi::class)
internal actual fun FontFamily.Resolver.withoutParagraphCache(block: () -> Unit) {
    val cache = (platformTypefacesLoader()?.fontCollection as? FontCollection)?.paragraphCache
    cache?.setEnabled(false)
    try {
        block()
    } finally {
        cache?.setEnabled(true)
    }
}
