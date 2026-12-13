/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals

/** The line the Who it’s for menu acts on ([line], counted from 0) and the selector written on it now, null for none. */
internal data class PlayersLine(val line: Int, val selector: String?)

/**
 * What the Who it’s for menu acts on for a caret at [caret] of [text]: the directive on the caret's line, else the start
 * of the section or grid it stands in ([ChordProConditionals.selectableLineAt]); null where nothing can take a selector.
 */
internal fun playersLineAt(text: String, caret: Int): PlayersLine? =
    ChordProConditionals.selectableLineAt(text, caret)?.let { PlayersLine(it, ChordProConditionals.selectorOnLine(text, it)) }

/** [text] with [selector] (an instrument's id, null for any instrument) written where [playersLineAt] says; null where nothing takes it. */
internal fun playersWritten(text: String, caret: Int, selector: String?): String? =
    ChordProConditionals.selectableLineAt(text, caret)?.let { ChordProConditionals.withSelectorOnLine(text, it, selector) }

/** Writes [selector] as [playersWritten] does into the field's text as it is now, one undo step, the caret kept on its line. */
internal fun TextFieldState.writePlayers(selector: String?) {
    val written = playersWritten(text.toString(), selection.min, selector)
    if (written == null) {
        println("Editor: players not set: nothing at the caret takes them")
        return
    }
    writeKeepingSelection(written)
    println("Editor: players set: ${selector ?: "any instrument"}")
}
