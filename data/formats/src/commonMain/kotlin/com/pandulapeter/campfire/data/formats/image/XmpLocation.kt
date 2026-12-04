/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.image

/**
 * The `exif:GPS…` properties of an XMP packet, whether written as attributes or as elements, each blanked out with spaces:
 * the packet stays well formed and as long as it was. One that is not closed ends the reading, so that no text is searched
 * through twice.
 */
internal object XmpLocation {

    private const val PROPERTY = "exif:GPS"

    /** Blanks the properties of the packet between [start] and [end]. Whether there were any. */
    fun cut(patch: BytePatch, start: Int, end: Int): Boolean {
        val source = patch.source
        var isChanged = false
        var offset = start
        while (true) {
            val name = source.indexOf(PROPERTY, offset, end)
            if (name < 0) return isChanged
            var nameEnd = name + PROPERTY.length
            while (nameEnd < end && isNameCharacter(source.u8(nameEnd))) nameEnd++
            val before = source.u8(name - 1)
            val isElement = before == '<'.code
            if (!isElement && !isSpace(before)) {
                offset = nameEnd
                continue
            }
            val propertyEnd = if (isElement) elementEnd(source, name, nameEnd, end) else attributeEnd(source, nameEnd, end)
            if (propertyEnd < 0) return isChanged
            patch.fill(if (isElement) name - 1 else name, propertyEnd, ' '.code.toByte())
            isChanged = true
            offset = propertyEnd
        }
    }

    private fun elementEnd(source: HeaderBytes, name: Int, nameEnd: Int, end: Int): Int {
        val tagEnd = source.indexOf(">", nameEnd, end)
        if (tagEnd < 0 || source.u8(tagEnd - 1) == '/'.code) return if (tagEnd < 0) -1 else tagEnd + 1
        val closing = "</" + (name until nameEnd).map { source.u8(it).toChar() }.toCharArray().concatToString() + ">"
        return source.indexOf(closing, tagEnd, end).let { if (it < 0) -1 else it + closing.length }
    }

    private fun attributeEnd(source: HeaderBytes, nameEnd: Int, end: Int): Int {
        val equals = skipSpaces(source, nameEnd, end)
        if (source.u8(equals) != '='.code) return -1
        val opening = skipSpaces(source, equals + 1, end)
        val quote = source.u8(opening).takeIf { it == '"'.code || it == '\''.code } ?: return -1
        return source.indexOf(quote.toChar().toString(), opening + 1, end).let { if (it < 0) -1 else it + 1 }
    }

    private fun skipSpaces(source: HeaderBytes, from: Int, end: Int): Int {
        var offset = from
        while (offset < end && isSpace(source.u8(offset))) offset++
        return offset
    }

    private fun isSpace(character: Int) = character == ' '.code || character in 0x09..0x0D

    private fun isNameCharacter(character: Int) = character.toChar().let { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }
}
