/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.document

/**
 * The encoding a Type 1 font program declares in the PostScript of its clear text, before the encrypted part its glyphs are
 * in: `StandardEncoding def`, or an array filled by a `dup 65 /A put` for each code used.
 */
internal object PdfType1Encoding {

    /** The text of each code, or null where [program] declares no encoding in either form. */
    fun read(program: ByteArray): Array<String?>? {
        val tokens = tokens(program).iterator()
        while (true) if (!tokens.hasNext()) return null else if (tokens.next() == "/Encoding") break
        if (!tokens.hasNext()) return null
        var token = tokens.next()
        if (token == "StandardEncoding") return PdfFont.standardEncoding
        val encoding = arrayOfNulls<String>(256)
        // The three tokens before the one read, the nearest first.
        var name = ""
        var code = ""
        var opening = ""
        // The array ends with `def`, or `readonly def`.
        while (token != "def") {
            if (token == "put" && opening == "dup" && name.startsWith('/')) {
                code.toIntOrNull()?.takeIf { it in 0..255 }?.let { encoding[it] = PdfFont.glyphName(name.drop(1)) }
            }
            opening = code
            code = name
            name = token
            if (!tokens.hasNext()) break
            token = tokens.next()
        }
        return encoding
    }

    /**
     * The words, names, and delimiters of the clear text at the head of [program], up to `eexec`, comments and strings left
     * out. The length the PDF declares for it is not asked, since it can be wrong.
     */
    private fun tokens(program: ByteArray): Sequence<String> = sequence {
        val end = minOf(program.size, MAX_CLEAR_TEXT)
        fun characterAt(index: Int) = (program[index].toInt() and 255).toChar()
        var index = 0
        while (index < end) {
            val character = characterAt(index)
            val start = index++
            when {
                character.isBlank() -> Unit
                character == '%' -> while (index < end && characterAt(index) !in "\r\n") index++
                character == '(' -> {
                    var depth = 1
                    while (index < end && depth > 0) when (characterAt(index++)) {
                        '\\' -> index++
                        '(' -> depth++
                        ')' -> depth--
                    }
                }
                character in DELIMITERS && character != '/' -> yield(character.toString())
                else -> {
                    while (index < end && characterAt(index).let { !it.isBlank() && it !in DELIMITERS }) index++
                    if (index - start <= PdfFontPrograms.MAX_NAME_LENGTH) {
                        val word = program.latin1(start, index)
                        if (word == "eexec") return@sequence
                        yield(word)
                    }
                }
            }
        }
    }

    private fun Char.isBlank() = this == ' ' || this in '\t'..'\r' || this == '\u0000'

    private const val DELIMITERS = "()<>[]{}/%"

    /** Many times the clear text of a font that names all of its codes. */
    private const val MAX_CLEAR_TEXT = 64 shl 10
}
