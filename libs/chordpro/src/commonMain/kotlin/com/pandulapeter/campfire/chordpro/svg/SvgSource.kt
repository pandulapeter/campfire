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

/** A picture a song writes out itself, [text] being its `<svg>` element as the file has it. Two of one text are equal. */
public class SvgSource(public val text: String) {

    /** What it draws, or null where it uses a part of SVG that is not drawn ([SvgPictureReader]): read once, when first asked for. */
    public val picture: SvgPicture? by lazy { SvgPictureReader.read(text) }

    override fun equals(other: Any?): Boolean = this === other || (other is SvgSource && other.text == text)

    override fun hashCode(): Int = text.hashCode()

    override fun toString(): String = "SvgSource(${text.take(40)})"
}
