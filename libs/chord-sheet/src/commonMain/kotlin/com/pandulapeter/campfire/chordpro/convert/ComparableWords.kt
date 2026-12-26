/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/** The words of [text] in small letters without what stands between them, for telling whether two lines say the same. */
internal fun comparableWords(text: String): List<String> = text.lowercase().split(wordGap).filter { it.isNotEmpty() }

private val wordGap = Regex("[^\\p{L}\\p{M}\\p{N}]+")
