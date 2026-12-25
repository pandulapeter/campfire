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

import com.pandulapeter.campfire.data.formats.zip.Inflater
import com.pandulapeter.campfire.data.model.importing.ImportLimits

/**
 * What the embedded font programs of a document say their codes mean, asked only for a code the PDF itself says nothing of
 * ([PdfFont]): each kind read here holds an encoding of its own, which names its glyphs. A program that holds none, names no
 * letters, or is broken says nothing, and its text stays as unreadable as the PDF left it.
 */
internal class PdfFontPrograms(private val file: PdfFile) {
    private val encodings = mutableMapOf<PdfStream, Array<String?>>()
    private var readSize = 0L

    /** The text of each of the 256 codes of the simple font [descriptor] describes, null where its program gives none. */
    fun encoding(descriptor: PdfDictionary?): Array<String?> = try {
        val type1 = file.resolve(descriptor?.get("FontFile")) as? PdfStream
        val compact = file.resolve(descriptor?.get("FontFile3")) as? PdfStream
        when {
            // Kept by program, since a producer may write a font dictionary for every page over one program.
            type1 != null -> encodings.getOrPut(type1) { read(type1, PdfType1Encoding::read) }
            compact != null && file.resolve(compact.dictionary["Subtype"]).name() == "Type1C" -> encodings.getOrPut(compact) { read(compact) { PdfCffEncoding.read(it) } }
            else -> NOTHING
        }
    } catch (exception: PdfLimitException) {
        throw exception
    } catch (exception: Exception) {
        if (file.isEncrypted) throw exception
        NOTHING
    }

    /**
     * The programs are read on a budget of their own, past which they say nothing: on the document's own budget of decoded
     * streams, a book that reads without them could be refused for a few glyphs they would add.
     */
    private fun read(program: PdfStream, encodingOf: (ByteArray) -> Array<String?>?): Array<String?> {
        if (readSize + program.length > MAX_READ_SIZE) return NOTHING
        // Charged in full until it has decoded, since one refused for its size has taken as much work as the largest.
        readSize += program.length + Inflater.MAX_ENTRY_SIZE
        return try {
            val bytes = PdfFilters.decode(program, file::resolve)
            readSize += bytes.size - Inflater.MAX_ENTRY_SIZE
            encodingOf(bytes)?.takeUnless(::isRepeatDots) ?: NOTHING
        } catch (exception: PdfLimitException) {
            throw exception
        } catch (exception: Exception) {
            if (file.isEncrypted) throw exception
            NOTHING
        }
    }

    /**
     * Whether a program of [encoding] was embedded for nothing but colons: the dots of repeat signs, which LaTeX's `songs`
     * package takes from a font of its own beside bars drawn as lines, never read. Without its bars such a sign is a stray
     * colon on every line of a repeat, chord rows included, which are then no rows of chords.
     */
    private fun isRepeatDots(encoding: Array<String?>) = encoding.filterNotNull().distinct() == listOf(":")

    companion object {
        /** The longest name a glyph can have in either kind of program. */
        const val MAX_NAME_LENGTH = 127

        /** What all the programs read from one document may take, encoded and decoded: a few broken ones leave room for the rest. */
        private const val MAX_READ_SIZE = 4L * ImportLimits.MAX_IMPORT_SIZE

        /** Never written to, like every encoding handed out. */
        private val NOTHING = arrayOfNulls<String>(256)
    }
}
