/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.formats.sqlite

/**
 * One row of a table, holding the columns [SqliteDatabase.readRows] was asked for. A value is asked for as what the
 * caller needs, whatever the row stores: any column of a SQLite table can hold any type. A column the table does not
 * have, one added after the row was written (its default is not read), and a value past the most a row is read are null,
 * as a `NULL` is.
 */
class SqliteRow internal constructor(private val values: Map<String, Any?>) {

    /** The value of [column] as text, a number written out, or null where it is none of either. */
    fun text(column: String): String? = when (val value = values[column]) {
        is String -> value
        is Double -> if (value % 1.0 == 0.0 && value in LONG_RANGE) value.toLong().toString() else value.toString()
        else -> value?.toString()
    }

    /** The value of [column] as a whole number, a fraction cut off and a text read as one, or null where it is none. */
    fun long(column: String): Long? = when (val value = values[column]) {
        is Long -> value
        is Double -> value.takeUnless { it.isNaN() }?.toLong()
        is String -> value.trim().let { it.toLongOrNull() ?: it.toDoubleOrNull()?.takeUnless(Double::isNaN)?.toLong() }
        else -> null
    }

    private companion object {
        val LONG_RANGE = -9e15..9e15
    }
}
