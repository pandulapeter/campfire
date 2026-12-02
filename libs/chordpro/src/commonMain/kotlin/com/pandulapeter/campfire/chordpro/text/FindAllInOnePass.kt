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

/**
 * Every match of this expression in [input], as [Regex.findAll] finds them, in time growing with [input]'s length alone.
 * On the JVM, [Regex.findAll] starts a new `Matcher` over the whole input for each match, which Android's ICU-backed one
 * answers by copying the input into ICU: a long line of many short words takes time growing with the square of its
 * length there, minutes for a hostile document a desktop reads in a second. Used wherever both the input and the number
 * of matches may be large; a result's [MatchResult.next] is [Regex.find]'s, one more search over the input.
 */
public expect fun Regex.findAllInOnePass(input: CharSequence): Sequence<MatchResult>
