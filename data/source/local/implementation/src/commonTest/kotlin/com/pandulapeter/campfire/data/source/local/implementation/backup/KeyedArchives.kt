/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

/**
 * An `NSKeyedArchiver` file whose root is [root]: a map is an object of the class its `$class` names, a list an `NSArray`, a
 * [Dictionary] an `NSDictionary`, a field that is [Itself] the object it is of, and null, a string, a number, or a boolean itself. A map or a [Dictionary]
 * that is there more than once is one object named as often.
 */
internal fun keyedArchive(root: Map<String, Any?>): ByteArray = KeyedArchiveWriter().write(root)

internal class Dictionary(val values: Map<String, Any?>)

internal object Itself

/** Writes the property list's objects one by one, a `ByteArray` each, naming the others by their index in two bytes. */
private class KeyedArchiveWriter {

    private val written = mutableListOf<ByteArray>()

    /** The app's own objects, by their indexes in [written]; the first stands for null. */
    private val archived = mutableListOf(add(string(NULL)))

    /** The object each map and dictionary was archived as. */
    private val places = mutableListOf<Pair<Any, Int>>()

    fun write(root: Map<String, Any?>): ByteArray {
        val rootReference = reference(root)
        val objects = add(marked(0xA, archived.size) + archived.map(::index).join())
        val top = dictionary(mapOf("root" to add(rootReference)))
        val list = dictionary(mapOf("\$archiver" to add(string("NSKeyedArchiver")), "\$objects" to objects, "\$top" to top))
        val offsets = written.runningFold(HEADER.size) { offset, bytes -> offset + bytes.size }
        val trailer = ByteArray(6) + byteArrayOf(4, 2) + number(written.size, 8) + number(list, 8) + number(offsets.last(), 8)
        return HEADER + written.join() + offsets.dropLast(1).map { number(it, 4) }.join() + trailer
    }

    /** Archives [value] as an object of the app's, and answers the reference naming it. */
    private fun reference(value: Any?): ByteArray {
        val place = if (value == null) 0 else places.firstOrNull { it.first === value }?.second ?: archived.size.also { place ->
            if (value is Map<*, *> || value is Dictionary) places += value to place
            archived += 0
            archived[place] = when (value) {
                is Map<*, *> -> dictionary(value.entries.associate { (key, field) -> key as String to add(if (field == Itself) named(place) else if (key == "\$class") reference(ClassName(field as String)) else reference(field)) })
                is ClassName -> dictionary(mapOf("\$classname" to add(string(value.name))))
                is List<*> -> dictionary(mapOf("NS.objects" to references(value)))
                is Dictionary -> dictionary(mapOf("NS.keys" to references(value.values.keys.toList()), "NS.objects" to references(value.values.values.toList())))
                is String -> add(string(value))
                is Boolean -> add(byteArrayOf(if (value) 9 else 8))
                is Int -> add(byteArrayOf(0x12) + number(value, 4))
                is Double -> add(byteArrayOf(0x23) + ByteArray(8) { (value.toRawBits() shr (56 - it * 8)).toByte() })
                else -> error("No property list holds $value.")
            }
        }
        return named(place)
    }

    private fun named(place: Int) = byteArrayOf(0x81.toByte()) + index(place)

    private class ClassName(val name: String)

    private fun references(values: List<Any?>) = values.map { add(reference(it)) }.let { add(marked(0xA, it.size) + it.map(::index).join()) }

    private fun dictionary(values: Map<String, Int>): Int {
        val keys = values.keys.map { add(string(it)) }
        return add(marked(0xD, values.size) + (keys + values.values).map(::index).join())
    }

    private fun add(bytes: ByteArray): Int = written.size.also { written += bytes }

    private fun string(text: String) =
        if (text.all { it.code < 0x80 }) marked(0x5, text.length) + text.encodeToByteArray() else marked(0x6, text.length) + text.map { number(it.code, 2) }.join()

    private fun marked(kind: Int, count: Int) =
        if (count < 15) byteArrayOf((kind * 16 + count).toByte()) else byteArrayOf((kind * 16 + 15).toByte(), 0x12) + number(count, 4)

    private fun index(value: Int) = number(value, 2)

    private fun number(value: Int, size: Int) = ByteArray(size) { at -> (size - 1 - at).let { if (it >= 4) 0 else (value shr (it * 8)).toByte() } }

    private fun List<ByteArray>.join() = fold(ArrayList<Byte>()) { all, bytes -> all.apply { addAll(bytes.asList()) } }.toByteArray()

    private companion object {
        const val NULL = "\$null"
        val HEADER = "bplist00".encodeToByteArray()
    }
}
