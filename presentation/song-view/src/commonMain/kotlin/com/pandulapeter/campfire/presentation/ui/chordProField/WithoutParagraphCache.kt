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

import androidx.compose.ui.text.font.FontFamily

/**
 * Lays out text in [block] without leaving any of it in the paragraph cache this resolver's texts share, for text whose
 * layouts are kept by their owner.
 *
 * Everywhere but on Android that cache is Skia's: 128 texts whatever their length, which passes over a text only while it
 * starts or ends as the last one it took in does, so that a text being typed into is not kept again at every letter. Any
 * other text taken in between two letters defeats that, and the cache then fills with whole copies of the text typed into,
 * hundreds of megabytes of a long song. Android has no such cache, so there it only runs [block].
 */
internal expect fun FontFamily.Resolver.withoutParagraphCache(block: () -> Unit)
