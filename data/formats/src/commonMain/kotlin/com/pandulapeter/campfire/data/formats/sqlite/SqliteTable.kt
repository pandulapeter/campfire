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
 * A table as the schema describes it: the page its rows start at, the names of the columns its records hold, in their
 * order, and which of them the row's own number stands for, where one does.
 */
internal class SqliteTable(val rootPage: Long, val columns: List<String>, val rowIdColumn: Int?) {

    /** The place of the column called [name] in a record, or null where the table has none. */
    fun indexOf(name: String) = columns.indexOfFirst { it.equals(name, ignoreCase = true) }.takeIf { it >= 0 }

    companion object {

        /**
         * The table [sql], the `CREATE TABLE` statement the schema keeps, creates. `ALTER TABLE … ADD COLUMN` adds the
         * column to the stored statement, so its columns are here too.
         */
        fun of(rootPage: Long, sql: String): SqliteTable {
            val definitions = definitionsIn(sql)
            val columns = mutableListOf<String>()
            val integerColumns = mutableSetOf<Int>()
            var rowIdColumn: Int? = null
            for (words in definitions) {
                val first = words.first()
                if (!first.isQuoted && first.text.uppercase() in CONSTRAINTS) {
                    // PRIMARY KEY (name), the other way a column is made the row's number.
                    val key = if (words.any { it.isWord("PRIMARY") }) words.firstNotNullOfOrNull { it.inner }?.singleOrNull()?.first()?.text else null
                    if (key != null) rowIdColumn = columns.indexOfFirst { it.equals(key, ignoreCase = true) }.takeIf { it in integerColumns }
                    continue
                }
                // A generated column has no place in a record unless it is stored.
                if (words.any { it.isWord("AS") } && words.none { it.isWord("STORED") }) continue
                if (words.getOrNull(1)?.isWord("INTEGER") == true) integerColumns += columns.size
                if (columns.size in integerColumns && words.any { it.isWord("PRIMARY") }) rowIdColumn = columns.size
                columns += first.text
            }
            return SqliteTable(rootPage = rootPage, columns = columns, rowIdColumn = rowIdColumn)
        }

        /** A word of a definition, or a pair of brackets, whose own definitions are its [inner] ones. */
        private class Word(val text: String, val isQuoted: Boolean = false, val inner: List<List<Word>>? = null) {
            fun isWord(keyword: String) = !isQuoted && inner == null && text.equals(keyword, ignoreCase = true)
        }

        /** The words of each definition between the statement's outermost brackets, which only their own brackets nest in. */
        private fun definitionsIn(sql: String): List<List<Word>> {
            val outer = mutableListOf<List<Word>>()
            var words = mutableListOf<Word>()
            var innerWords = mutableListOf<Word>()
            val inner = mutableListOf<List<Word>>()
            var depth = 0
            var at = 0
            fun add(word: Word) {
                if (depth == 1) words += word else if (depth == 2) innerWords += word
            }
            while (at < sql.length) {
                val character = sql[at]
                when {
                    sql.startsWith("--", at) -> at = sql.indexOf('\n', at).takeIf { it >= 0 } ?: sql.length
                    sql.startsWith("/*", at) -> at = sql.indexOf("*/", at + 2).takeIf { it >= 0 }?.plus(2) ?: sql.length
                    character == '(' -> {
                        depth++
                        at++
                    }
                    character == ')' || (character == ',' && depth in 1..2) -> {
                        if (depth == 1) {
                            if (words.isNotEmpty()) outer += words
                            words = mutableListOf()
                        } else if (depth == 2) {
                            if (innerWords.isNotEmpty()) inner += innerWords
                            innerWords = mutableListOf()
                            if (character == ')') {
                                words += Word(text = "()", inner = inner.toList())
                                inner.clear()
                            }
                        }
                        if (character == ')' && --depth <= 0) return outer
                        at++
                    }
                    character in QUOTES -> {
                        val end = QUOTES.getValue(character)
                        val text = StringBuilder()
                        at++
                        while (at < sql.length) {
                            if (sql[at] == end) {
                                // A quote inside a quoted name is written twice.
                                if (end == ']' || sql.getOrNull(at + 1) != end) break
                                at++
                            }
                            text.append(sql[at++])
                        }
                        at++
                        add(Word(text = text.toString(), isQuoted = true))
                    }
                    character.isNamePart -> {
                        val start = at
                        while (at < sql.length && sql[at].isNamePart) at++
                        add(Word(text = sql.substring(start, at)))
                    }
                    else -> at++
                }
            }
            return outer
        }

        private val Char.isNamePart get() = isLetterOrDigit() || this == '_' || this == '$' || code > 0x7F

        private val QUOTES = mapOf('"' to '"', '\'' to '\'', '`' to '`', '[' to ']')

        private val CONSTRAINTS = setOf("CONSTRAINT", "PRIMARY", "UNIQUE", "CHECK", "FOREIGN")
    }
}
