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

/** Font programs of a few empty glyphs, holding only what names them: enough for a reader of their encodings. */
internal object PdfTestFonts {

    /** A Type 1 program whose built-in encoding is [encoding], the PostScript after `/Encoding`. */
    fun type1(encoding: String) = ("%!PS-AdobeFont-1.0: Sample 003.002\n%%Title: (Sample)\n11 dict begin\n/FontType 1 def\n/FontInfo 2 dict dup begin\n" +
        "/Notice (Made \\(up\\) for a test, /Encoding of its own) readonly def\nend readonly def\n/Encoding $encoding\ncurrentdict end\ncurrentfile eexec\n" +
        "dup 65 /Z put def").encodeToByteArray()

    /** The array form of [type1]'s encoding, as TeX writes it. */
    fun type1Array(vararg codes: Pair<Int, String>) = "256 array\n0 1 255 {1 index exch /.notdef put} for\n" +
        codes.joinToString("") { (code, name) -> "dup $code /$name put\n" } + "readonly def"

    /**
     * A CFF program with [glyphs] glyphs, their [charset] and [encoding] tables as the format writes them, and [strings] of
     * the font's own, which number from 391. [isKeyed] makes it a font whose glyphs have numbers and no names.
     */
    fun compact(glyphs: Int, charset: ByteArray, encoding: ByteArray, strings: List<String> = emptyList(), isKeyed: Boolean = false): ByteArray {
        val header = byteArrayOf(1, 0, 4, 1) + index(listOf("Sample".encodeToByteArray()))
        val tail = index(strings.map { it.encodeToByteArray() }) + index(emptyList())
        val glyphIndex = index(List(glyphs) { byteArrayOf(14) })
        fun topDictionary(tables: Int): ByteArray {
            // A real number first, whose digits are no operators: -2.25.
            val keyed = if (isKeyed) number(391) + number(392) + number(0) + byteArrayOf(12, 30) else byteArrayOf(30, 0xe2.toByte(), 0xa2.toByte(), 0x5f, 12, 7)
            return keyed + number(tables) + 15 + number(tables + charset.size) + 16 + number(tables + charset.size + encoding.size) + 17
        }
        // Every number takes five bytes, so the dictionary is as long whatever the tables' place turns out to be.
        val tables = header.size + index(listOf(topDictionary(0))).size + tail.size
        return header + index(listOf(topDictionary(tables))) + tail + charset + encoding + glyphIndex
    }

    private fun number(value: Int) = byteArrayOf(29, (value ushr 24).toByte(), (value ushr 16).toByte(), (value ushr 8).toByte(), value.toByte())

    private fun index(entries: List<ByteArray>): ByteArray {
        if (entries.isEmpty()) return byteArrayOf(0, 0)
        val offsets = entries.runningFold(1) { offset, entry -> offset + entry.size }
        return byteArrayOf((entries.size ushr 8).toByte(), entries.size.toByte(), 2) +
            offsets.flatMap { listOf((it ushr 8).toByte(), it.toByte()) } + entries.flatMap { it.toList() }
    }

    /** A one-page document showing [content] in a font of [program], held as [key], and whatever [font] says of it. */
    fun document(content: String, program: ByteArray, key: String = "FontFile", font: String = "", extra: (PdfTestWriter) -> Unit = {}) = PdfTestWriter.song(
        content = content,
        font = "/Type /Font /Subtype /Type1 /BaseFont /ABCDEF+Sample /FontDescriptor 6 0 R $font",
        extra = { writer ->
            writer.add("<< /Type /FontDescriptor /FontName /ABCDEF+Sample /Flags 4 /$key 7 0 R >>")
            writer.stream(program, if (key == "FontFile3") "/Subtype /Type1C" else "/Length1 1")
            extra(writer)
        },
    )
}
