/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.svg

/** A length with or without its `px`, which is the only unit abc2svg writes. */
public fun parseSvgLength(value: String): Float? = value.trim().removeSuffix("px").toFloatOrNull()

/** A list of numbers separated by commas or spaces (`x="12.0,4.5"`, `5,10`), or null where one is not a number. */
public fun parseSvgNumbers(value: String): List<Float>? = value.split(',', ' ', '\n', '\t').filter { it.isNotBlank() }.map {
    parseSvgLength(it) ?: return null
}
