/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.musicxml

import com.pandulapeter.campfire.data.formats.document.XmlElement
import kotlin.math.roundToInt

/** This element's number, a microtone's rounded, or null where it holds none. */
internal fun XmlElement.number() = text.trim().toDoubleOrNull()?.takeIf { it.isFinite() }?.roundToInt()

/** The text of the child called [name] on one line, or null where it is missing or blank. */
internal fun XmlElement.value(name: String) = child(name)?.text?.oneLine()

internal fun String.oneLine() = split(WHITESPACE).filter { it.isNotEmpty() }.joinToString(" ").takeIf { it.isNotEmpty() }

internal fun XmlElement.childrenNamed(name: String) = children.filter { it.localName == name }

private val WHITESPACE = Regex("[\\s\\u00a0]+")
