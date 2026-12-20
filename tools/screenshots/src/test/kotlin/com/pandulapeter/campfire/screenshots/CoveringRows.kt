/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

/**
 * Rows of one choice per setting, where setting `i` has `sizes[i]` values, in which every pair of values of two settings
 * is in at least one row, and every one of [required] (a choice by setting, of as many settings as it names) is whole in
 * one. Two settings that clash do so whatever the rest are, so a few dozen rows find what all the combinations would.
 *
 * Greedy rather than the smallest there are, and the same at every run: each row starts from a required combination, or
 * from the first pair still missing, and gives every other setting the value that brings the most missing pairs. Where
 * several bring as many, the rows take turns at them, so that more than pairs meet once few pairs are missing.
 */
internal fun coveringRows(sizes: List<Int>, required: List<Map<Int, Int>> = emptyList()): List<List<Int>> {
    val missing = sizes.indices.flatMap { first ->
        (first + 1 until sizes.size).flatMap { second ->
            (0 until sizes[first]).flatMap { a -> (0 until sizes[second]).map { b -> Choice(first, a) to Choice(second, b) } }
        }
    }.toMutableSet()
    val starts = ArrayDeque(required)
    val rows = mutableListOf<List<Int>>()
    while (starts.isNotEmpty() || missing.isNotEmpty()) {
        val row = (starts.removeFirstOrNull() ?: missing.first().let { (a, b) -> mapOf(a.setting to a.value, b.setting to b.value) }).toMutableMap()
        // The settings with the most values first: theirs are the pairs that take the most rows to cover.
        (sizes.indices - row.keys).sortedByDescending { sizes[it] }.forEach { setting ->
            val values = List(sizes[setting]) { (rows.size + setting + it) % sizes[setting] }
            row[setting] = values.maxBy { value -> row.count { pairOf(Choice(it.key, it.value), Choice(setting, value)) in missing } }
        }
        val choices = sizes.indices.map { Choice(it, row.getValue(it)) }
        choices.forEachIndexed { index, choice -> choices.drop(index + 1).forEach { missing -= choice to it } }
        rows += choices.map { it.value }
    }
    return rows
}

private data class Choice(val setting: Int, val value: Int)

private fun pairOf(one: Choice, other: Choice) = if (one.setting < other.setting) one to other else other to one
