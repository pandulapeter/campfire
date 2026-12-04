/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.shortcuts

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.utf16CodePoint

/** The key of every letter, by its capital. */
val letterKeys: Map<Char, Key> = listOf(
    Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
    Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
).mapIndexed { index, key -> 'A' + index to key }.toMap()

private val lettersByKey = letterKeys.entries.associate { (letter, key) -> key to letter }

/**
 * Where a Latin layout may have a letter besides the letters' own places (M on AZERTY's semicolon, half of Dvorak). The
 * others are never looked at: iOS gives an arrow the name of its constant, "UIKeyInputUpArrow", for the text it types.
 */
private val punctuationKeys = setOf(
    Key.Semicolon, Key.Comma, Key.Period, Key.Slash, Key.Apostrophe, Key.LeftBracket, Key.RightBracket, Key.Minus, Key.Equals, Key.Backslash, Key.Grave,
)

/**
 * The letter a press means to a shortcut, as a capital, or null for none: the one printed on the key, so that Undo is the
 * Z of a QWERTZ and of an AZERTY keyboard too, and [physicalLetter], the US layout's in the same place, where [typed] is of
 * another script (Greek, Hebrew, Ukrainian), whose keyboards print both.
 */
fun shortcutLetter(typed: Char, physicalLetter: Char?): Char? = when (typed) {
    in 'a'..'z' -> typed.uppercaseChar()
    in 'A'..'Z' -> typed
    // AZERTY's comma is where a US keyboard has its M.
    in '!'..'~' -> null
    else -> physicalLetter
}

/** The key pressed, a letter's going by the layout ([shortcutLetter]), which [KeyEvent.key] does not on iOS. */
val KeyEvent.shortcutKey: Key get() = shortcutKey(key = key, codePoint = utf16CodePoint)

internal fun shortcutKey(key: Key, codePoint: Int): Key {
    val physicalLetter = lettersByKey[key]
    if (physicalLetter == null && key !in punctuationKeys) return key
    // With Ctrl held iOS gives the control character: 1 for A, 26 for Z.
    val typed = if (physicalLetter != null && codePoint in 1..26) 'A' + codePoint - 1 else codePoint.toChar()
    val letter = shortcutLetter(typed = typed, physicalLetter = physicalLetter)
    return if (letter == null && physicalLetter == null) key else letterKeys[letter] ?: Key.Unknown
}
