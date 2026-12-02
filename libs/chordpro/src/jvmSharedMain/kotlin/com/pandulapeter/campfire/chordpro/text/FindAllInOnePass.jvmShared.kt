/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

/** One `Matcher` walks the whole input; each match is kept as a snapshot, since the matcher moves on. */
public actual fun Regex.findAllInOnePass(input: CharSequence): Sequence<MatchResult> = sequence {
    val matcher = toPattern().matcher(input)
    while (matcher.find()) yield(SnapshotMatchResult(matcher.toMatchResult(), input, this@findAllInOnePass))
}

/** A [MatchResult] over a `java.util.regex.MatchResult` taken from a matcher that has moved on since. */
private class SnapshotMatchResult(
    private val match: java.util.regex.MatchResult,
    private val input: CharSequence,
    private val regex: Regex,
) : MatchResult {
    override val range: IntRange get() = match.start() until match.end()
    override val value: String get() = match.group()
    override val groups: MatchGroupCollection = object : AbstractCollection<MatchGroup?>(), MatchGroupCollection {
        override val size: Int get() = match.groupCount() + 1
        override fun iterator(): Iterator<MatchGroup?> = (0 until size).asSequence().map(::get).iterator()
        override fun get(index: Int): MatchGroup? = match.group(index)?.let { MatchGroup(it, match.start(index) until match.end(index)) }
    }
    override val groupValues: List<String> = object : AbstractList<String>() {
        override val size: Int get() = match.groupCount() + 1
        override fun get(index: Int): String = match.group(index).orEmpty()
    }

    override fun next(): MatchResult? {
        val start = match.end() + if (match.end() == match.start()) 1 else 0
        return if (start <= input.length) regex.find(input, start) else null
    }
}
