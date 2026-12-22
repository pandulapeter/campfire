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
 * The objects an Apple app wrote with `NSKeyedArchiver`: a binary property list whose `$objects` are the app's, each a
 * dictionary of its fields and its class, naming the others by their place among them, and whose `$top` names the first.
 */
class KeyedArchive private constructor(private val list: BinaryPropertyList, private val objects: IntArray) {

    /** The fields of one of the app's objects; a value that is missing, null, or of another kind is null. */
    inner class Node internal constructor(private val fields: BinaryPropertyList.Dictionary) {

        val className get() = node(CLASS)?.text("\$classname")

        /** A string, a number, or a boolean as text; a date as its seconds since 2001. */
        fun text(field: String): String? = when (val value = valueOf(field)) {
            // The string or the date itself and nothing further in, since a damaged one may name the object it is in.
            is BinaryPropertyList.Dictionary -> Node(value).let { plainText(it.valueOf("NS.string")) ?: plainText(it.valueOf("NS.time")) }
            else -> plainText(value)
        }

        /** A number, a real one without its fraction, or a boolean as 1 or 0. */
        fun long(field: String): Long? = when (val value = valueOf(field)) {
            is Long -> value
            is Double -> value.toLong()
            is Boolean -> if (value) 1L else 0L
            else -> (value as? String)?.also(list::chargeText)?.trim()?.toLongOrNull()
        }

        fun node(field: String): Node? = (valueOf(field) as? BinaryPropertyList.Dictionary)?.let(::Node)

        /** The objects of the array [field] is, those that are no objects of the app's left out. */
        fun nodes(field: String): List<Node> = node(field)?.items("NS.objects").orEmpty().mapNotNull { (it as? BinaryPropertyList.Dictionary)?.let(::Node) }

        /** The dictionary [field] is, its plain values as text; any other is left out. */
        fun textByKey(field: String): Map<String, String> {
            val dictionary = node(field) ?: return emptyMap()
            val values = dictionary.items("NS.objects")
            return dictionary.items("NS.keys").mapIndexedNotNull { index, key ->
                val value = values.getOrNull(index)
                if (key is String) plainText(value)?.let { key to it } else null
            }.toMap()
        }

        private fun items(field: String): List<Any?> =
            (fields.entries[field]?.let(list::objectAt) as? BinaryPropertyList.Items)?.indexes?.map {
                list.chargeItem()
                resolved(list.objectAt(it))
            }.orEmpty()

        private fun plainText(value: Any?) = when (value) {
            is String -> value.also(list::chargeText)
            is Long, is Double, is Boolean -> value.toString()
            else -> null
        }

        private fun valueOf(field: String) = fields.entries[field]?.let { resolved(list.objectAt(it)) }
    }

    /** What the app archived. */
    val root: Node?
        get() = ((list.objectAt(list.top) as? BinaryPropertyList.Dictionary)?.entries?.get(TOP)?.let(list::objectAt) as? BinaryPropertyList.Dictionary)
            ?.let { Node(it).node("root") }

    /** The object [value] names, or itself where it is no reference; the first object stands for null. */
    private fun resolved(value: Any?): Any? = when {
        value !is BinaryPropertyList.Reference -> value
        value.index == 0 -> null
        else -> objects.getOrNull(value.index)?.let(list::objectAt)
    }

    companion object {
        private const val CLASS = "\$class"
        private const val TOP = "\$top"
        private const val OBJECTS = "\$objects"

        /** The archive [bytes] are, or null where they are another property list. Throws [PropertyListException] for a damaged one, here or as it is read. */
        fun read(bytes: ByteArray): KeyedArchive? {
            val list = BinaryPropertyList(bytes)
            val top = list.objectAt(list.top) as? BinaryPropertyList.Dictionary ?: return null
            val objects = top.entries[OBJECTS]?.let(list::objectAt) as? BinaryPropertyList.Items ?: return null
            return KeyedArchive(list, objects.indexes)
        }
    }
}
