/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.plist

/**
 * Apple's binary property list: a table of objects, each at an offset of its own, which name each other by their index. An
 * object is read when it is asked for, and once, since a file names the same one as often as it likes.
 *
 * Every offset, count, and length is the file's own claim, so each is held to the bytes there are. Objects may overlap, so
 * what all of them hold together is held to [MAX_READ_RATIO] times the file: no real one reads a byte twice. What a reader
 * walks through is charged each time it does ([chargeItem], [chargeText]), since a file may name one long array or text from
 * thousands of others.
 */
internal class BinaryPropertyList(private val bytes: ByteArray) {

    /** A dictionary's values by their keys, as the indexes of their objects. */
    class Dictionary(val entries: Map<String, Int>)

    /** An array's objects by their indexes. */
    class Items(val indexes: IntArray)

    /** A keyed archive's reference to one of the archive's own objects. */
    class Reference(val index: Int)

    private val offsetSize: Int
    private val referenceSize: Int
    private val objectCount: Int
    private val offsetTable: Int
    private val objects = HashMap<Int, Any>()
    private var budget = bytes.size.toLong() * MAX_READ_RATIO
    private var walkedText = 0L
    private var held = 0

    /** The object the list is, by its index. */
    val top: Int

    init {
        if (!isBinaryPropertyList(bytes) || bytes.size < SIGNATURE.size + TRAILER_SIZE) throw PropertyListException("No binary property list.")
        val trailer = bytes.size - TRAILER_SIZE
        offsetSize = bytes[trailer + 6].toInt()
        referenceSize = bytes[trailer + 7].toInt()
        if (offsetSize !in 1..8 || referenceSize !in 1..8) throw PropertyListException("Offsets of $offsetSize and references of $referenceSize bytes.")
        objectCount = countOf(unsigned(trailer + 8, 8))
        top = countOf(unsigned(trailer + 16, 8))
        offsetTable = countOf(unsigned(trailer + 24, 8))
        requireBytes(offsetTable, objectCount.toLong() * offsetSize)
    }

    /**
     * The object at [index]: a [String], a [Long], a [Double] (a date too, in seconds since 2001), a [Boolean], a [Dictionary],
     * [Items], or a [Reference], and null for one of another kind.
     */
    fun objectAt(index: Int): Any? = objects[index] ?: read(index)?.also {
        chargeItem()
        objects[index] = it
    }

    /** Counts an object, a dictionary's entry, or an item of an array walked through, each of which takes memory many times its bytes. */
    fun chargeItem() {
        if (++held > MAX_HELD) throw PropertyListException("The objects name more than $MAX_HELD others.")
    }

    /** Counts a [text] handed to a reader, which may read it from its start to its end. */
    fun chargeText(text: String) {
        walkedText += text.length
        if (walkedText > bytes.size.toLong() * MAX_WALK_RATIO) throw PropertyListException("The objects name the same texts too many times.")
    }

    private fun read(index: Int): Any? {
        if (index !in 0 until objectCount) throw PropertyListException("Object $index is outside $objectCount.")
        val offset = countOf(unsigned(offsetTable + index * offsetSize, offsetSize))
        val marker = unsigned(offset, 1).toInt()
        val low = marker and 0x0F
        return when (marker shr 4) {
            0x0 -> if (marker == 0x08) false else if (marker == 0x09) true else null
            0x1 -> if (low <= 3) unsigned(offset + 1, 1 shl low) else null
            0x2, 0x3 -> when (low) {
                2 -> Float.fromBits(unsigned(offset + 1, 4).toInt()).toDouble()
                3 -> Double.fromBits(unsigned(offset + 1, 8))
                else -> null
            }
            0x5, 0x7 -> body(offset, low, itemSize = 1).let { (start, count) -> bytes.decodeToString(start, start + count) }
            0x6 -> body(offset, low, itemSize = 2).let { (start, count) -> CharArray(count) { unsigned(start + it * 2, 2).toInt().toChar() }.concatToString() }
            0x8 -> Reference(countOf(unsigned(offset + 1, low + 1)))
            0xA -> body(offset, low, itemSize = referenceSize, heldSize = Int.SIZE_BYTES).let { (start, count) -> Items(references(start, count)) }
            0xD -> body(offset, low, itemSize = referenceSize * 2, heldSize = Int.SIZE_BYTES * 2).let { (start, count) ->
                val values = references(start + count * referenceSize, count)
                // A key that is itself a collection is no key, and reading it as one could go round in circles.
                Dictionary(
                    buildMap {
                        references(start, count).forEachIndexed { at, key ->
                            chargeItem()
                            keyAt(key)?.let { put(it, values[at]) }
                        }
                    },
                )
            }
            else -> null
        }
    }

    private fun keyAt(index: Int): String? {
        if (index !in 0 until objectCount) return null
        return if (unsigned(countOf(unsigned(offsetTable + index * offsetSize, offsetSize)), 1).toInt() shr 4 in 0x5..0x7) objectAt(index) as? String else null
    }

    /** Where the items of the object at [offset] start, and how many there are: its marker's [low] bits, or the number after it where those are full. One takes [heldSize] bytes once read. */
    private fun body(offset: Int, low: Int, itemSize: Int, heldSize: Int = itemSize): Pair<Int, Int> {
        var start = offset + 1
        var count = low.toLong()
        if (low == 0x0F) {
            val size = 1 shl (unsigned(start, 1).toInt() and 0x0F)
            if (size > 8) throw PropertyListException("A count of $size bytes.")
            count = unsigned(start + 1, size)
            start += 1 + size
        }
        if (count !in 0..bytes.size) throw PropertyListException("$count items are more than the file holds.")
        requireBytes(start, count * itemSize)
        budget -= count * heldSize
        if (budget < 0) throw PropertyListException("The objects hold more than the file.")
        return start to count.toInt()
    }

    private fun references(start: Int, count: Int) = IntArray(count) { countOf(unsigned(start + it * referenceSize, referenceSize)) }

    private fun countOf(value: Long): Int = if (value in 0..bytes.size) value.toInt() else throw PropertyListException("$value is outside the file.")

    private fun unsigned(offset: Int, length: Int): Long {
        requireBytes(offset, length.toLong())
        var value = 0L
        for (index in offset until offset + length) value = (value shl 8) or (bytes[index].toLong() and 0xFF)
        return value
    }

    private fun requireBytes(offset: Int, count: Long) {
        if (offset < 0 || offset > bytes.size - count) throw PropertyListException("$count byte(s) at $offset are outside ${bytes.size}.")
    }

    companion object {
        private val SIGNATURE = "bplist00".encodeToByteArray()
        private const val TRAILER_SIZE = 32
        private const val MAX_READ_RATIO = 4

        /** A text is read from the file once, but a set asks for a song's name each time it plays the song. */
        private const val MAX_WALK_RATIO = 16

        /** Twice what a set of the largest size an import reads would hold, at a few hundred for each song of 7 KB. */
        private const val MAX_HELD = 1_000_000

        fun isBinaryPropertyList(bytes: ByteArray) = bytes.size >= SIGNATURE.size && SIGNATURE.indices.all { bytes[it] == SIGNATURE[it] }
    }
}
