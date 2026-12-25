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
 * The encoding of a Compact Font Format program (Adobe Technical Note 5176), which PDFs call Type 1C: its codes name glyphs
 * by their numbers, the charset names those by string numbers, and a string is one of the format's own or the font's. Only
 * the tables on that way are read, each entry found by its offset, and nothing is taken to be in range before it is checked:
 * an index past an array's end is no exception on the web but the end of the app.
 */
internal class PdfCffEncoding private constructor(private val program: ByteArray) {

    /** A table of [count] entries found through the offsets at [offsets], each [offsetSize] bytes, and ending at [end]. */
    private class Index(val count: Int, val offsetSize: Int, val offsets: Int, val data: Int, val end: Int)

    private class TopDictionary(val charset: Int, val encoding: Int, val glyphs: Int)

    private fun read(): Array<String?>? {
        val topDictionaries = index(index(byte(2)).end)
        val strings = index(topDictionaries.end)
        val top = topDictionary(entry(topDictionaries, 0)) ?: return null
        if (top.encoding == STANDARD_ENCODING) return PdfFont.standardEncoding
        // The expert encoding and charsets are of small capitals, old style figures, and fractions.
        if (top.encoding == EXPERT_ENCODING || top.charset in EXPERT_CHARSETS) return null
        val glyphs = IntArray(256)
        val names = IntArray(256)
        encoding(top.encoding, glyphs, names)
        charset(top.charset, glyphs, names, glyphCount = uint(top.glyphs, 2))
        return Array(256) { code -> names[code].takeIf { it > 0 }?.let { name(it, strings) }?.let { PdfFont.glyphName(it) } }
    }

    /** What the dictionary in [range] says of the tables asked for, or null for a font whose glyphs have numbers and no names. */
    private fun topDictionary(range: IntRange): TopDictionary? {
        var charset = ISO_ADOBE_CHARSET
        var encoding = STANDARD_ENCODING
        var glyphs = 0
        var operand = 0
        var at = range.first
        while (at <= range.last) {
            when (val first = byte(at++)) {
                CHARSET -> charset = operand
                ENCODING -> encoding = operand
                CHAR_STRINGS -> glyphs = operand
                ESCAPE -> if (byte(at++) == REGISTRY_ORDERING_SUPPLEMENT) return null
                28 -> { operand = uint(at, 2).toShort().toInt(); at += 2 }
                29 -> { operand = uint(at, 4); at += 4 }
                // A real number, two digits a byte, until a half byte of ones.
                30 -> do { val digits = byte(at++) } while (digits and 15 != 15 && digits shr 4 != 15)
                in 32..246 -> operand = first - 139
                in 247..250 -> operand = (first - 247) * 256 + byte(at++) + 108
                in 251..254 -> operand = -(first - 251) * 256 - byte(at++) - 108
            }
        }
        return TopDictionary(charset, encoding, glyphs)
    }

    /** Sets the number of the glyph of each code of the encoding at [offset], and the name of one given it directly. */
    private fun encoding(offset: Int, glyphs: IntArray, names: IntArray) {
        val format = byte(offset)
        val count = byte(offset + 1)
        var at = offset + 2
        var glyph = 1
        when (format and 127) {
            0 -> repeat(count) { glyphs[byte(at++)] = glyph++ }
            1 -> repeat(count) {
                val first = byte(at++)
                val last = first + byte(at++)
                require(last <= 255)
                for (code in first..last) glyphs[code] = glyph++
            }
            else -> error("CFF encoding format")
        }
        if (format and 128 != 0) repeat(byte(at++)) {
            names[byte(at)] = uint(at + 1, 2)
            at += 3
        }
    }

    /** Names the glyph of each code by the charset at [offset], walked once, no further than the last glyph asked for. */
    private fun charset(offset: Int, glyphs: IntArray, names: IntArray, glyphCount: Int) {
        val codes = glyphs.indices.filter { glyphs[it] in 1..<glyphCount && names[it] == 0 }.sortedBy { glyphs[it] }
        if (offset == ISO_ADOBE_CHARSET) return codes.forEach { names[it] = glyphs[it] }
        val format = byte(offset)
        require(format in 0..2)
        var at = offset + 1
        // The range read last: its first glyph, that glyph's name, and its last glyph, the names between counting up.
        var first = 1
        var name = 0
        var last = 0
        for (code in codes) {
            while (glyphs[code] > last) {
                first = last + 1
                name = uint(at, 2)
                last = first + uint(at + 2, format)
                at += 2 + format
            }
            names[code] = name + glyphs[code] - first
        }
    }

    private fun name(number: Int, strings: Index): String? {
        if (number < STANDARD_STRINGS) return standardNames.getOrNull(number) ?: ligatures[number]
        if (number - STANDARD_STRINGS >= strings.count) return null
        val range = entry(strings, number - STANDARD_STRINGS)
        return if (range.last - range.first < PdfFontPrograms.MAX_NAME_LENGTH) program.latin1(range.first, range.last + 1) else null
    }

    private fun index(at: Int): Index {
        val count = uint(at, 2)
        if (count == 0) return Index(count = 0, offsetSize = 1, offsets = at + 2, data = at + 2, end = at + 2)
        val offsetSize = byte(at + 2)
        require(offsetSize in 1..4)
        // Offsets count from the byte before the data.
        val data = at + 3 + (count + 1) * offsetSize - 1
        return Index(count, offsetSize, offsets = at + 3, data = data, end = data + offset(at + 3 + count * offsetSize, offsetSize))
    }

    private fun entry(index: Index, number: Int): IntRange {
        require(number in 0..<index.count)
        val at = index.offsets + number * index.offsetSize
        val start = index.data + offset(at, index.offsetSize)
        val end = index.data + offset(at + index.offsetSize, index.offsetSize)
        require(end in start..program.size)
        return start..<end
    }

    /** An offset within the program, so that adding it to a place in the program cannot overflow. */
    private fun offset(at: Int, size: Int): Int = uint(at, size).also { require(it in 1..program.size) }

    private fun uint(at: Int, size: Int): Int {
        var value = 0
        repeat(size) { value = (value shl 8) or byte(at + it) }
        return value
    }

    private fun byte(at: Int): Int {
        require(at in program.indices) { "Truncated CFF program" }
        return program[at].toInt() and 255
    }

    companion object {
        /** The text of each code, or null where [program] names no letters. Throws on a malformed one. */
        fun read(program: ByteArray): Array<String?>? = PdfCffEncoding(program).read()

        private const val CHARSET = 15
        private const val ENCODING = 16
        private const val CHAR_STRINGS = 17
        private const val ESCAPE = 12
        private const val REGISTRY_ORDERING_SUPPLEMENT = 30

        private const val STANDARD_ENCODING = 0
        private const val EXPERT_ENCODING = 1
        private const val ISO_ADOBE_CHARSET = 0
        private val EXPERT_CHARSETS = 1..2

        /** How many strings the format has of its own, which the font's are numbered after. */
        private const val STANDARD_STRINGS = 391

        /** The format's own strings that name letters and signs, by their numbers; those after them are expert glyphs and weights. */
        private val standardNames = (
            ".notdef space exclam quotedbl numbersign dollar percent ampersand quoteright parenleft parenright asterisk " +
            "plus comma hyphen period slash zero one two three four five six seven eight nine colon semicolon less equal " +
            "greater question at A B C D E F G H I J K L M N O P Q R S T U V W X Y Z bracketleft backslash bracketright " +
            "asciicircum underscore quoteleft a b c d e f g h i j k l m n o p q r s t u v w x y z braceleft bar " +
            "braceright asciitilde exclamdown cent sterling fraction yen florin section currency quotesingle quotedblleft " +
            "guillemotleft guilsinglleft guilsinglright fi fl endash dagger daggerdbl periodcentered paragraph bullet " +
            "quotesinglbase quotedblbase quotedblright guillemotright ellipsis perthousand questiondown grave acute " +
            "circumflex tilde macron breve dotaccent dieresis ring cedilla hungarumlaut ogonek caron emdash AE " +
            "ordfeminine Lslash Oslash OE ordmasculine ae dotlessi lslash oslash oe germandbls onesuperior logicalnot mu " +
            "trademark Eth onehalf plusminus Thorn onequarter divide brokenbar degree thorn threequarters twosuperior " +
            "registered minus eth multiply threesuperior copyright Aacute Acircumflex Adieresis Agrave Aring Atilde " +
            "Ccedilla Eacute Ecircumflex Edieresis Egrave Iacute Icircumflex Idieresis Igrave Ntilde Oacute Ocircumflex " +
            "Odieresis Ograve Otilde Scaron Uacute Ucircumflex Udieresis Ugrave Yacute Ydieresis Zcaron aacute " +
            "acircumflex adieresis agrave aring atilde ccedilla eacute ecircumflex edieresis egrave iacute icircumflex " +
            "idieresis igrave ntilde oacute ocircumflex odieresis ograve otilde scaron uacute ucircumflex udieresis " +
            "ugrave yacute ydieresis zcaron"
            ).split(' ')

        /** The expert glyphs that are letters of a text all the same. */
        private val ligatures = mapOf(266 to "ff", 267 to "ffi", 268 to "ffl")
    }
}
